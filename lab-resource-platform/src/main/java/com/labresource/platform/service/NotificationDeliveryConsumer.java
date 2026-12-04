package com.labresource.platform.service;

import com.labresource.platform.entity.*;
import com.labresource.platform.repository.NotificationDeliveryRepository;
import com.labresource.platform.repository.NotificationPreferenceRepository;
import com.labresource.platform.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class NotificationDeliveryConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryConsumer.class);
    public static final int MAX_RETRY_ATTEMPTS = 3;

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final EmailChannelService emailChannelService;
    private final SmsProvider smsProvider;
    private final FirebasePushService firebasePushService;
    private final TransactionTemplate requiresNewTemplate;

    public NotificationDeliveryConsumer(
            NotificationRepository notificationRepository,
            NotificationDeliveryRepository deliveryRepository,
            NotificationPreferenceRepository preferenceRepository,
            EmailChannelService emailChannelService,
            SmsProvider smsProvider,
            FirebasePushService firebasePushService,
            PlatformTransactionManager transactionManager) {
        this.notificationRepository = notificationRepository;
        this.deliveryRepository = deliveryRepository;
        this.preferenceRepository = preferenceRepository;
        this.emailChannelService = emailChannelService;
        this.smsProvider = smsProvider;
        this.firebasePushService = firebasePushService;
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void processNotificationDelivery(Long notificationId) {
        if (notificationId == null) {
            return;
        }
        ensureDeliveryRowsExist(notificationId);

        for (NotificationChannel channel : NotificationChannel.values()) {
            try {
                requiresNewTemplate.executeWithoutResult(status ->
                        processSingleChannel(notificationId, channel, false)
                );
            } catch (Exception ex) {
                log.error("Failed processing notification {} channel {}: {}",
                        notificationId, channel, ex.getMessage(), ex);
            }
        }
    }

    public void retryDelivery(Long deliveryId) {
        if (deliveryId == null) {
            return;
        }
        try {
            requiresNewTemplate.executeWithoutResult(status -> {
                NotificationDelivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                        .orElse(null);
                if (delivery == null) {
                    return;
                }
                if (delivery.getStatus() != DeliveryStatus.FAILED
                        || delivery.getAttemptCount() >= MAX_RETRY_ATTEMPTS) {
                    return;
                }
                executeDeliveryAttempt(delivery, true);
            });
        } catch (Exception ex) {
            log.error("Retry failed unexpectedly for delivery {}: {}", deliveryId, ex.getMessage(), ex);
        }
    }

    public boolean ensureDeliveryRowsExist(Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId).orElse(null);
        if (notification == null) {
            return false;
        }
        for (NotificationChannel channel : NotificationChannel.values()) {
            try {
                requiresNewTemplate.executeWithoutResult(status -> {
                    if (!deliveryRepository.existsByNotification_IdAndChannel(notificationId, channel)) {
                        Notification ref = notificationRepository.getReferenceById(notificationId);
                        NotificationDelivery delivery = new NotificationDelivery();
                        delivery.setNotification(ref);
                        delivery.setChannel(channel);
                        delivery.setStatus(DeliveryStatus.PENDING);
                        delivery.setAttemptCount(0);
                        deliveryRepository.saveAndFlush(delivery);
                    }
                });
            } catch (DataIntegrityViolationException ignored) {
                // Another concurrent worker already inserted the unique (notification_id, channel) record.
            }
        }
        return true;
    }

    private void processSingleChannel(Long notificationId, NotificationChannel channel, boolean isRetry) {
        NotificationDelivery delivery = deliveryRepository
                .findByNotificationIdAndChannelForUpdate(notificationId, channel)
                .orElse(null);
        if (delivery == null) {
            return;
        }

        // Strict idempotency: never re-send already delivered or intentionally skipped channels.
        if (delivery.getStatus() == DeliveryStatus.SENT || delivery.getStatus() == DeliveryStatus.SKIPPED) {
            return;
        }
        if (!isRetry && delivery.getAttemptCount() >= MAX_RETRY_ATTEMPTS) {
            return;
        }

        executeDeliveryAttempt(delivery, isRetry);
    }

    private void executeDeliveryAttempt(NotificationDelivery delivery, boolean isRetry) {
        Notification notification = delivery.getNotification();
        User recipient = notification.getRecipient();
        NotificationPreference pref = preferenceRepository.findByUser_Id(recipient.getId()).orElse(null);

        boolean emailEnabled = pref == null || pref.isEmailEnabled();
        boolean smsEnabled = pref != null && pref.isSmsEnabled();
        boolean pushEnabled = pref != null && pref.isPushEnabled();

        LocalDateTime attemptTime = LocalDateTime.now(ZoneOffset.UTC);

        switch (delivery.getChannel()) {
            case EMAIL -> {
                if (!emailEnabled) {
                    delivery.setStatus(DeliveryStatus.SKIPPED);
                    delivery.setFailureReason("Email notifications disabled by user preference");
                    delivery.setLastAttemptAt(attemptTime);
                    deliveryRepository.save(delivery);
                    return;
                }
                EmailChannelService.EmailDispatchResult result =
                        emailChannelService.sendNotificationEmail(notification, recipient);
                delivery.setAttemptCount(delivery.getAttemptCount() + 1);
                delivery.setLastAttemptAt(attemptTime);
                if (result.sent()) {
                    delivery.setStatus(DeliveryStatus.SENT);
                    delivery.setDeliveredAt(attemptTime);
                    delivery.setFailureReason(null);
                } else {
                    delivery.setStatus(DeliveryStatus.FAILED);
                    delivery.setFailureReason(result.detail());
                }
                deliveryRepository.save(delivery);
            }
            case SMS -> {
                if (!smsEnabled) {
                    delivery.setStatus(DeliveryStatus.SKIPPED);
                    delivery.setFailureReason("SMS notifications disabled by user preference");
                    delivery.setLastAttemptAt(attemptTime);
                    deliveryRepository.save(delivery);
                    return;
                }
                if (recipient.getPhoneNumber() == null || recipient.getPhoneNumber().isBlank()) {
                    delivery.setStatus(DeliveryStatus.SKIPPED);
                    delivery.setFailureReason("Recipient phone number is missing");
                    delivery.setLastAttemptAt(attemptTime);
                    deliveryRepository.save(delivery);
                    return;
                }
                SmsProvider.SmsDispatchResult result = smsProvider.sendSms(recipient, notification);
                delivery.setAttemptCount(delivery.getAttemptCount() + 1);
                delivery.setLastAttemptAt(attemptTime);
                if (result.sent()) {
                    delivery.setStatus(DeliveryStatus.SENT);
                    delivery.setDeliveredAt(attemptTime);
                    delivery.setFailureReason(null);
                } else {
                    delivery.setStatus(DeliveryStatus.FAILED);
                    delivery.setFailureReason(result.detail());
                }
                deliveryRepository.save(delivery);
            }
            case PUSH -> {
                if (!pushEnabled) {
                    delivery.setStatus(DeliveryStatus.SKIPPED);
                    delivery.setFailureReason("Push notifications disabled by user preference");
                    delivery.setLastAttemptAt(attemptTime);
                    deliveryRepository.save(delivery);
                    return;
                }
                FirebasePushService.PushDispatchResult result =
                        firebasePushService.sendPushNotification(recipient.getId(), notification);
                delivery.setLastAttemptAt(attemptTime);
                if (result.status() == DeliveryStatus.SKIPPED) {
                    delivery.setStatus(DeliveryStatus.SKIPPED);
                    delivery.setFailureReason(result.detail());
                } else if (result.status() == DeliveryStatus.SENT) {
                    delivery.setAttemptCount(delivery.getAttemptCount() + 1);
                    delivery.setStatus(DeliveryStatus.SENT);
                    delivery.setDeliveredAt(attemptTime);
                    delivery.setFailureReason(null);
                } else {
                    delivery.setAttemptCount(delivery.getAttemptCount() + 1);
                    delivery.setStatus(DeliveryStatus.FAILED);
                    delivery.setFailureReason(result.detail());
                }
                deliveryRepository.save(delivery);
            }
        }
    }
}
