package com.labresource.platform;

import com.labresource.platform.dto.NotificationDeliveryMessage;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import com.labresource.platform.scheduler.NotificationDeliveryScheduler;
import com.labresource.platform.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificationDeliveryUnitTest {

    @Test
    void emailSuccessAndDuplicateConsumerMessageDoesNotSendTwice() {
        NotificationRepository notificationRepo = mock(NotificationRepository.class);
        NotificationDeliveryRepository deliveryRepo = mock(NotificationDeliveryRepository.class);
        NotificationPreferenceRepository prefRepo = mock(NotificationPreferenceRepository.class);
        NotificationDeviceRepository deviceRepo = mock(NotificationDeviceRepository.class);
        NotificationLinkResolver linkResolver = new NotificationLinkResolver();

        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> mailProvider = mock(ObjectProvider.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailProvider.getIfAvailable()).thenReturn(mailSender);

        EmailChannelService emailService = new EmailChannelService(
                mailProvider, linkResolver, "smtp.example.com", "noreply@lab.local", "http://localhost:5173"
        );
        SmsProvider smsProvider = new UnconfiguredSmsProvider(false);
        FirebasePushService pushService = new FirebasePushService(deviceRepo, linkResolver, false, "");

        PlatformTransactionManager txMgr = mock(PlatformTransactionManager.class);
        when(txMgr.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        User user = new User();
        user.setId(42L);
        user.setEmail("researcher@inst.edu");
        user.setFullName("Researcher");

        Notification notification = new Notification();
        notification.setId(99L);
        notification.setRecipient(user);
        notification.setNotificationType(NotificationType.BOOKING_CONFIRMED);
        notification.setTitle("Booking confirmed");
        notification.setMessage("Your booking #10 was approved.");
        notification.setReferenceType("BOOKING");
        notification.setReferenceId(10L);

        NotificationPreference pref = new NotificationPreference();
        pref.setUser(user);
        pref.setEmailEnabled(true);
        pref.setSmsEnabled(false);
        pref.setPushEnabled(false);

        NotificationDelivery emailDelivery = new NotificationDelivery();
        emailDelivery.setId(1L);
        emailDelivery.setNotification(notification);
        emailDelivery.setChannel(NotificationChannel.EMAIL);
        emailDelivery.setStatus(DeliveryStatus.PENDING);

        NotificationDelivery smsDelivery = new NotificationDelivery();
        smsDelivery.setId(2L);
        smsDelivery.setNotification(notification);
        smsDelivery.setChannel(NotificationChannel.SMS);
        smsDelivery.setStatus(DeliveryStatus.PENDING);

        NotificationDelivery pushDelivery = new NotificationDelivery();
        pushDelivery.setId(3L);
        pushDelivery.setNotification(notification);
        pushDelivery.setChannel(NotificationChannel.PUSH);
        pushDelivery.setStatus(DeliveryStatus.PENDING);

        when(notificationRepo.findById(99L)).thenReturn(Optional.of(notification));
        when(notificationRepo.getReferenceById(99L)).thenReturn(notification);
        when(deliveryRepo.existsByNotification_IdAndChannel(eq(99L), any())).thenReturn(true);
        when(prefRepo.findByUser_Id(42L)).thenReturn(Optional.of(pref));
        when(deliveryRepo.findByNotificationIdAndChannelForUpdate(99L, NotificationChannel.EMAIL))
                .thenReturn(Optional.of(emailDelivery));
        when(deliveryRepo.findByNotificationIdAndChannelForUpdate(99L, NotificationChannel.SMS))
                .thenReturn(Optional.of(smsDelivery));
        when(deliveryRepo.findByNotificationIdAndChannelForUpdate(99L, NotificationChannel.PUSH))
                .thenReturn(Optional.of(pushDelivery));

        NotificationDeliveryConsumer consumer = new NotificationDeliveryConsumer(
                notificationRepo, deliveryRepo, prefRepo, emailService, smsProvider, pushService, txMgr
        );

        // First delivery
        consumer.processNotificationDelivery(99L);
        assertEquals(DeliveryStatus.SENT, emailDelivery.getStatus());
        assertEquals(1, emailDelivery.getAttemptCount());
        assertNotNull(emailDelivery.getDeliveredAt());
        assertEquals(DeliveryStatus.SKIPPED, smsDelivery.getStatus());
        assertEquals(DeliveryStatus.SKIPPED, pushDelivery.getStatus());
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));

        // Duplicate broker message must NOT send a second email
        consumer.processNotificationDelivery(99L);
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
        assertEquals(1, emailDelivery.getAttemptCount());
    }

    @Test
    void emailFailureMarksFailedAndRetryStopsAfterThreeAttempts() {
        NotificationRepository notificationRepo = mock(NotificationRepository.class);
        NotificationDeliveryRepository deliveryRepo = mock(NotificationDeliveryRepository.class);
        NotificationPreferenceRepository prefRepo = mock(NotificationPreferenceRepository.class);
        NotificationDeviceRepository deviceRepo = mock(NotificationDeviceRepository.class);
        NotificationLinkResolver linkResolver = new NotificationLinkResolver();

        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> mailProvider = mock(ObjectProvider.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        doThrow(new RuntimeException("SMTP timeout")).when(mailSender).send(any(SimpleMailMessage.class));
        when(mailProvider.getIfAvailable()).thenReturn(mailSender);

        EmailChannelService emailService = new EmailChannelService(
                mailProvider, linkResolver, "smtp.example.com", "noreply@lab.local", "http://localhost:5173"
        );
        SmsProvider smsProvider = new UnconfiguredSmsProvider(false);
        FirebasePushService pushService = new FirebasePushService(deviceRepo, linkResolver, false, "");

        PlatformTransactionManager txMgr = mock(PlatformTransactionManager.class);
        when(txMgr.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        User user = new User();
        user.setId(55L);
        user.setEmail("labuser@inst.edu");

        Notification notification = new Notification();
        notification.setId(77L);
        notification.setRecipient(user);
        notification.setNotificationType(NotificationType.BOOKING_REJECTED);
        notification.setTitle("Booking rejected");
        notification.setMessage("Rejected.");
        notification.setReferenceType("BOOKING");
        notification.setReferenceId(5L);

        NotificationDelivery delivery = new NotificationDelivery();
        delivery.setId(10L);
        delivery.setNotification(notification);
        delivery.setChannel(NotificationChannel.EMAIL);
        delivery.setStatus(DeliveryStatus.FAILED);
        delivery.setAttemptCount(1);

        when(deliveryRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(delivery));
        when(prefRepo.findByUser_Id(55L)).thenReturn(Optional.empty());

        NotificationDeliveryConsumer consumer = new NotificationDeliveryConsumer(
                notificationRepo, deliveryRepo, prefRepo, emailService, smsProvider, pushService, txMgr
        );

        // Retry 2
        consumer.retryDelivery(10L);
        assertEquals(DeliveryStatus.FAILED, delivery.getStatus());
        assertEquals(2, delivery.getAttemptCount());
        assertTrue(delivery.getFailureReason().contains("SMTP timeout"));

        // Retry 3
        consumer.retryDelivery(10L);
        assertEquals(DeliveryStatus.FAILED, delivery.getStatus());
        assertEquals(3, delivery.getAttemptCount());

        // Attempt 4 must be blocked by max 3 attempt limit
        consumer.retryDelivery(10L);
        assertEquals(3, delivery.getAttemptCount());
        verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
    }

    @Test
    void smsMissingPhoneAndPushNoTokenAreSkippedCleanly() {
        NotificationRepository notificationRepo = mock(NotificationRepository.class);
        NotificationDeliveryRepository deliveryRepo = mock(NotificationDeliveryRepository.class);
        NotificationPreferenceRepository prefRepo = mock(NotificationPreferenceRepository.class);
        NotificationDeviceRepository deviceRepo = mock(NotificationDeviceRepository.class);
        NotificationLinkResolver linkResolver = new NotificationLinkResolver();

        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> mailProvider = mock(ObjectProvider.class);
        EmailChannelService emailService = new EmailChannelService(
                mailProvider, linkResolver, "", "noreply@lab.local", "http://localhost:5173"
        );
        SmsProvider smsProvider = new UnconfiguredSmsProvider(false);
        FirebasePushService pushService = new FirebasePushService(deviceRepo, linkResolver, false, "");

        PlatformTransactionManager txMgr = mock(PlatformTransactionManager.class);
        when(txMgr.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        User user = new User();
        user.setId(88L);
        user.setEmail("u@inst.edu");
        user.setPhoneNumber(null);

        Notification notification = new Notification();
        notification.setId(88L);
        notification.setRecipient(user);
        notification.setNotificationType(NotificationType.WAITLIST_OFFER);
        notification.setTitle("Waitlist offer");
        notification.setMessage("Accept within 15 min");

        NotificationPreference pref = new NotificationPreference();
        pref.setUser(user);
        pref.setEmailEnabled(false);
        pref.setSmsEnabled(true); // Even if enabled, missing phone must SKIP
        pref.setPushEnabled(true); // Even if enabled, empty device tokens must SKIP

        NotificationDelivery emailD = new NotificationDelivery();
        emailD.setNotification(notification);
        emailD.setChannel(NotificationChannel.EMAIL);
        NotificationDelivery smsD = new NotificationDelivery();
        smsD.setNotification(notification);
        smsD.setChannel(NotificationChannel.SMS);
        NotificationDelivery pushD = new NotificationDelivery();
        pushD.setNotification(notification);
        pushD.setChannel(NotificationChannel.PUSH);

        when(notificationRepo.findById(88L)).thenReturn(Optional.of(notification));
        when(deliveryRepo.existsByNotification_IdAndChannel(eq(88L), any())).thenReturn(true);
        when(prefRepo.findByUser_Id(88L)).thenReturn(Optional.of(pref));
        when(deviceRepo.findByUser_IdOrderByLastUsedAtDesc(88L)).thenReturn(List.of());
        when(deliveryRepo.findByNotificationIdAndChannelForUpdate(88L, NotificationChannel.EMAIL))
                .thenReturn(Optional.of(emailD));
        when(deliveryRepo.findByNotificationIdAndChannelForUpdate(88L, NotificationChannel.SMS))
                .thenReturn(Optional.of(smsD));
        when(deliveryRepo.findByNotificationIdAndChannelForUpdate(88L, NotificationChannel.PUSH))
                .thenReturn(Optional.of(pushD));

        NotificationDeliveryConsumer consumer = new NotificationDeliveryConsumer(
                notificationRepo, deliveryRepo, prefRepo, emailService, smsProvider, pushService, txMgr
        );

        consumer.processNotificationDelivery(88L);

        assertEquals(DeliveryStatus.SKIPPED, emailD.getStatus());
        assertEquals(DeliveryStatus.SKIPPED, smsD.getStatus());
        assertTrue(smsD.getFailureReason().contains("phone number is missing"));
        assertEquals(DeliveryStatus.SKIPPED, pushD.getStatus());
        assertTrue(pushD.getFailureReason().contains("No registered push devices"));
    }

    @Test
    void pickupSchedulerSeedsAndRepublishesOrphanedNotifications() {
        NotificationRepository notificationRepo = mock(NotificationRepository.class);
        NotificationDeliveryRepository deliveryRepo = mock(NotificationDeliveryRepository.class);
        NotificationDeliveryConsumer consumer = mock(NotificationDeliveryConsumer.class);
        NotificationDeliveryPublisher publisher = mock(NotificationDeliveryPublisher.class);

        Notification orphan = new Notification();
        orphan.setId(501L);
        orphan.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));

        when(notificationRepo.findNotificationsWithoutDeliveriesOlderThan(any()))
                .thenReturn(List.of(orphan));

        NotificationDeliveryScheduler scheduler = new NotificationDeliveryScheduler(
                deliveryRepo, notificationRepo, consumer, publisher
        );

        scheduler.pickupOrphanedNotifications();

        verify(publisher).publishDelivery(501L);
    }

    @Test
    void rabbitPublisherSwallowsBrokerOutageAndListenerHandlesPayloads() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        doThrow(new AmqpConnectException(new RuntimeException("Broker down")))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        RabbitNotificationDeliveryPublisher publisher = new RabbitNotificationDeliveryPublisher(
                rabbitTemplate, "labresource.notifications.exchange", "notification.delivery"
        );
        assertDoesNotThrow(() -> publisher.publishDelivery(123L));

        NotificationDeliveryConsumer consumer = mock(NotificationDeliveryConsumer.class);
        RabbitNotificationDeliveryListener listener = new RabbitNotificationDeliveryListener(consumer);

        listener.handleDeliveryMessage(null);
        listener.handleDeliveryMessage(new NotificationDeliveryMessage("m1", null, java.time.Instant.now()));
        verifyNoInteractions(consumer);

        listener.handleDeliveryMessage(new NotificationDeliveryMessage("m2", 123L, java.time.Instant.now()));
        verify(consumer).processNotificationDelivery(123L);
    }
}
