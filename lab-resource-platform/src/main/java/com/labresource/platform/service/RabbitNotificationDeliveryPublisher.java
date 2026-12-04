package com.labresource.platform.service;

import com.labresource.platform.dto.NotificationDeliveryMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.notification.broker", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitNotificationDeliveryPublisher implements NotificationDeliveryPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitNotificationDeliveryPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String routingKey;

    public RabbitNotificationDeliveryPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.notification.rabbitmq.exchange:labresource.notifications.exchange}") String exchangeName,
            @Value("${app.notification.rabbitmq.routing-key:notification.delivery}") String routingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.routingKey = routingKey;
    }

    @Override
    public void publishDelivery(Long notificationId) {
        if (notificationId == null) {
            return;
        }
        NotificationDeliveryMessage payload = new NotificationDeliveryMessage(
                UUID.randomUUID().toString(),
                notificationId,
                Instant.now()
        );
        try {
            rabbitTemplate.convertAndSend(exchangeName, routingKey, payload);
        } catch (AmqpException ex) {
            // Never propagate post-commit broker outages back to callers; pickup job retries orphaned rows.
            log.error("Failed to publish notification {} to RabbitMQ exchange {} ({}): {}",
                    notificationId, exchangeName, routingKey, ex.getMessage());
        }
    }
}
