package com.labresource.platform.service;

import com.labresource.platform.dto.NotificationDeliveryMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.notification.broker", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitNotificationDeliveryListener {

    private static final Logger log = LoggerFactory.getLogger(RabbitNotificationDeliveryListener.class);

    private final NotificationDeliveryConsumer deliveryConsumer;

    public RabbitNotificationDeliveryListener(NotificationDeliveryConsumer deliveryConsumer) {
        this.deliveryConsumer = deliveryConsumer;
    }

    @RabbitListener(queues = "${app.notification.rabbitmq.queue:labresource.notifications.delivery.queue}")
    public void handleDeliveryMessage(NotificationDeliveryMessage message) {
        if (message == null || message.notificationId() == null) {
            log.warn("Ignored malformed RabbitMQ notification delivery payload: {}", message);
            return;
        }
        deliveryConsumer.processNotificationDelivery(message.notificationId());
    }
}
