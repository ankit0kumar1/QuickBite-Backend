// dto/DeliveryEvent.java
// Published to RabbitMQ when delivery status changes
package com.quickbite.delivery.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryEvent {

    private Integer orderId;
    private Integer customerId;
    private Integer agentId;
    private String  agentName;
    private String  agentPhone;

    // ASSIGNED, PICKED_UP, DELIVERED, FAILED
    private String  deliveryStatus;

    // Human readable message for notification
    private String  message;
}