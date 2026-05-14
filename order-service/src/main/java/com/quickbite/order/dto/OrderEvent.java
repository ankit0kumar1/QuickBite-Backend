package com.quickbite.order.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderEvent {

    private Integer orderId;
    private Integer customerId;
    private Integer restaurantId;
    private Integer ownerId;
    private Integer deliveryAgentId;

    // "PLACED", "CONFIRMED", "PREPARING",
    // "PICKED_UP", "DELIVERED", "CANCELLED"
    private String orderStatus;

    // Human readable message
    private String message;

    // Payment info
    private Double finalAmount;
    private String modeOfPayment;
}
