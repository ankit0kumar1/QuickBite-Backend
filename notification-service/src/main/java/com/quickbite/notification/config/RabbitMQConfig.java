package com.quickbite.notification.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // ── Injected from application.yml ─────────────────
    @Value("${rabbitmq.exchange}")
    private String exchange;

    @Value("${rabbitmq.queue}")
    private String queue;

    @Value("${rabbitmq.routing-key}")
    private String routingKey;
    
    @Value("${rabbitmq.delivery-routing-key}")
    private String deliveryRoutingKey;

    @Value("${rabbitmq.delivery-queue}")
    private String deliveryQueue;

    // ── 1. Declare the Queue ───────────────────────────
    // durable = true → queue survives RabbitMQ restart
    @Bean
    public Queue notificationQueue() {
        return new Queue(queue, true);
    }

    // ── 2. Declare the Exchange ────────────────────────
    // TopicExchange → supports pattern-based routing keys
    // e.g. "order.*" matches "order.notification"
    @Bean
    public TopicExchange quickbiteExchange() {
        return new TopicExchange(exchange);
    }

    // ── 3. Bind Queue to Exchange via Routing Key ──────
    // Messages sent with routing key "order.notification"
    // will be delivered to "notification.queue"
    @Bean
    public Binding notificationBinding() {
        return BindingBuilder
                .bind(notificationQueue())
                .to(quickbiteExchange())
                .with(routingKey);
    }

    // ── 4. JSON Message Converter ──────────────────────
    // Converts OrderEvent Java object ↔ JSON automatically
    // Without this, RabbitMQ uses Java serialization (bad)
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    // ── 5. RabbitTemplate ─────────────────────────────
    // Used by order-service to PUBLISH messages
    // We configure it here so it uses JSON converter
    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate =
                new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(
                jsonMessageConverter());
        return rabbitTemplate;
    }
    @Bean
    public Queue deliveryNotificationQueue() {
        return new Queue(deliveryQueue, true);
    }

    @Bean
    public Binding deliveryNotificationBinding() {
        return BindingBuilder
            .bind(deliveryNotificationQueue())
            .to(quickbiteExchange())
            .with(deliveryRoutingKey);
    }
}