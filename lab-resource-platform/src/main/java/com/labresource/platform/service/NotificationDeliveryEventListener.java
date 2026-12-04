package com.labresource.platform.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationDeliveryEventListener {

    private final NotificationDeliveryPublisher deliveryPublisher;
    private final NotificationWebSocketService webSocketService;

    public NotificationDeliveryEventListener(
            NotificationDeliveryPublisher deliveryPublisher,
            NotificationWebSocketService webSocketService) {
        this.deliveryPublisher = deliveryPublisher;
        this.webSocketService = webSocketService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        webSocketService.pushUnreadCount(event.recipientId(), event.recipientEmail());
        deliveryPublisher.publishDelivery(event.notificationId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
    public void onUnreadCountChanged(NotificationCountChangedEvent event) {
        webSocketService.pushUnreadCount(event.recipientId(), event.recipientEmail());
    }
}
