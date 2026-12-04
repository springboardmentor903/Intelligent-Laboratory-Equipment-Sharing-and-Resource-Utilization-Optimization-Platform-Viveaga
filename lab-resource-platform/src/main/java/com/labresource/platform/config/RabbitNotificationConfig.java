package com.labresource.platform.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.notification.broker", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitNotificationConfig {

    @Value("${app.notification.rabbitmq.exchange:labresource.notifications.exchange}")
    private String exchangeName;

    @Value("${app.notification.rabbitmq.queue:labresource.notifications.delivery.queue}")
    private String queueName;

    @Value("${app.notification.rabbitmq.routing-key:notification.delivery}")
    private String routingKey;

    @Value("${app.notification.rabbitmq.dlx:labresource.notifications.dlx}")
    private String dlxName;

    @Value("${app.notification.rabbitmq.dlq:labresource.notifications.dlq}")
    private String dlqName;

    @Value("${app.notification.rabbitmq.dlq-routing-key:notification.delivery.dlq}")
    private String dlqRoutingKey;

    @Value("${app.notification.rabbitmq.dlq-enabled:true}")
    private boolean dlqEnabled;

    @Bean
    public DirectExchange notificationExchange() {
        return ExchangeBuilder.directExchange(exchangeName).durable(true).build();
    }

    @Bean
    public Queue notificationDeliveryQueue() {
        QueueBuilder builder = QueueBuilder.durable(queueName);
        if (dlqEnabled) {
            builder.withArgument("x-dead-letter-exchange", dlxName)
                    .withArgument("x-dead-letter-routing-key", dlqRoutingKey);
        }
        return builder.build();
    }

    @Bean
    public Binding notificationDeliveryBinding(
            Queue notificationDeliveryQueue,
            DirectExchange notificationExchange) {
        return BindingBuilder.bind(notificationDeliveryQueue)
                .to(notificationExchange)
                .with(routingKey);
    }

    @Bean
    public DirectExchange notificationDeadLetterExchange() {
        return ExchangeBuilder.directExchange(dlxName).durable(true).build();
    }

    @Bean
    public Queue notificationDeadLetterQueue() {
        return QueueBuilder.durable(dlqName).build();
    }

    @Bean
    public Binding notificationDeadLetterBinding(
            Queue notificationDeadLetterQueue,
            DirectExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(notificationDeadLetterQueue)
                .to(notificationDeadLetterExchange)
                .with(dlqRoutingKey);
    }

    @Bean
    public MessageConverter notificationMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        admin.setIgnoreDeclarationExceptions(true);
        return admin;
    }
}
