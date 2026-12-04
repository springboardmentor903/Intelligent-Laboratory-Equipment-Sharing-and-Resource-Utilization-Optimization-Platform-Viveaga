package com.labresource.platform.scheduler;

import com.labresource.platform.entity.Notification;
import com.labresource.platform.repository.NotificationDeliveryRepository;
import com.labresource.platform.repository.NotificationRepository;
import com.labresource.platform.service.NotificationDeliveryConsumer;
import com.labresource.platform.service.NotificationDeliveryPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Component
public class NotificationDeliveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryScheduler.class);

    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryConsumer deliveryConsumer;
    private final NotificationDeliveryPublisher deliveryPublisher;

    public NotificationDeliveryScheduler(
            NotificationDeliveryRepository deliveryRepository,
            NotificationRepository notificationRepository,
            NotificationDeliveryConsumer deliveryConsumer,
            NotificationDeliveryPublisher deliveryPublisher) {
        this.deliveryRepository = deliveryRepository;
        this.notificationRepository = notificationRepository;
        this.deliveryConsumer = deliveryConsumer;
        this.deliveryPublisher = deliveryPublisher;
    }

    // Retry failed deliveries every 5 minutes (up to 3 attempts total).
    @Scheduled(fixedRate = 300000)
    public void retryFailedDeliveries() {
        List<Long> retryIds = deliveryRepository.findFailedDeliveryIdsForRetry(
                NotificationDeliveryConsumer.MAX_RETRY_ATTEMPTS
        );
        for (Long deliveryId : retryIds) {
            try {
                deliveryConsumer.retryDelivery(deliveryId);
            } catch (Exception ex) {
                log.error("Failed retrying notification delivery {}: {}", deliveryId, ex.getMessage(), ex);
            }
        }
    }

    // Periodically pick up notifications older than 2 minutes without any delivery records.
    @Scheduled(fixedRate = 120000)
    public void pickupOrphanedNotifications() {
        LocalDateTime cutoff = LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2);
        List<Notification> orphaned = notificationRepository.findNotificationsWithoutDeliveriesOlderThan(cutoff);
        for (Notification notification : orphaned) {
            try {
                deliveryPublisher.publishDelivery(notification.getId());
            } catch (Exception ex) {
                log.error("Failed pickup dispatch for orphaned notification {}: {}",
                        notification.getId(), ex.getMessage(), ex);
            }
        }
    }
}
