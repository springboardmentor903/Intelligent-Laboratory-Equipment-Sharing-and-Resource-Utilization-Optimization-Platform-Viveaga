package com.labresource.platform.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Legacy in-JVM async delivery publisher retained behind {@code app.notification.broker=async}
 * as a non-broker fallback while RabbitMQ is active by default.
 */
@Service
@ConditionalOnProperty(name = "app.notification.broker", havingValue = "async")
public class AsyncNotificationDeliveryPublisher implements NotificationDeliveryPublisher {

    private final NotificationDeliveryConsumer deliveryConsumer;

    public AsyncNotificationDeliveryPublisher(NotificationDeliveryConsumer deliveryConsumer) {
        this.deliveryConsumer = deliveryConsumer;
    }

    @Override
    @Async("notificationTaskExecutor")
    public void publishDelivery(Long notificationId) {
        deliveryConsumer.processNotificationDelivery(notificationId);
    }
}
