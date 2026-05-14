package com.quickbite.notification.dto;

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

    // e.g. "PLACED", "CONFIRMED", "PREPARING",
    //      "PICKED_UP", "DELIVERED", "CANCELLED"
    private String orderStatus;

    // Human readable message
    // e.g. "Your order has been confirmed!"
    private String message;

    // Payment info (for payment notifications)
    private Double finalAmount;
    private String modeOfPayment;
}
