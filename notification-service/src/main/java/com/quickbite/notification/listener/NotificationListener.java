package com.quickbite.notification.listener;

import com.quickbite.notification.dto.DeliveryEvent;
import com.quickbite.notification.dto.OrderEvent;
import com.quickbite.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationListener {

    private final NotificationService notificationService;

    // ── Listens to notification.queue ─────────────────
    // Triggered automatically when order-service
    // publishes an OrderEvent to RabbitMQ
    @RabbitListener(queues = "${rabbitmq.queue}")
    public void handleOrderNotification(OrderEvent event) {

        log.info("═══════════════════════════════════════");
        log.info("RabbitMQ Event Received!");
        log.info("OrderId   : {}", event.getOrderId());
        log.info("CustomerId: {}", event.getCustomerId());
        log.info("Status    : {}", event.getOrderStatus());
        log.info("═══════════════════════════════════════");

        try {
            notificationService.handleOrderEvent(event);
            log.info("Notification saved successfully " +
                    "for orderId={}", event.getOrderId());

        } catch (Exception e) {
            // Log error but don't rethrow —
            // we don't want RabbitMQ to requeue infinitely
            log.error("Failed to process OrderEvent " +
                    "for orderId={} | error={}",
                    event.getOrderId(), e.getMessage());
        }
    }
    @RabbitListener(queues = "${rabbitmq.delivery-queue}")
    public void handleDeliveryNotification(
            DeliveryEvent event) {

        log.info("═══════════════════════════════════════");
        log.info("Delivery Event Received!");
        log.info("OrderId   : {}", event.getOrderId());
        log.info("CustomerId: {}", event.getCustomerId());
        log.info("Status    : {}", event.getDeliveryStatus());
        log.info("═══════════════════════════════════════");

        try {
            notificationService.handleDeliveryEvent(event);
        } catch (Exception e) {
            log.error("Failed to process DeliveryEvent: {}",
                e.getMessage());
        }
    }
}