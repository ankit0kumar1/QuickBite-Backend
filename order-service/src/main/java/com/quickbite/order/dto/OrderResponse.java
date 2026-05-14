// dto/OrderResponse.java
package com.quickbite.order.dto;

import com.quickbite.order.entity.Order.OrderStatus;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderResponse {
    private Integer             orderId;
    private Integer             customerId;
    private Integer             restaurantId;
    private Integer             deliveryAgentId;
    private List<OrderItemResponse> orderItems;
    private Double              totalAmount;
    private Double              discountAmount;
    private Double              finalAmount;
    private String              modeOfPayment;
    private OrderStatus         orderStatus;
    private LocalDateTime       orderDate;
    private LocalDateTime       estimatedDelivery;
    private String              deliveryAddress;
    private Double              deliveryLatitude;
    private Double              deliveryLongitude;
    private String              specialInstructions;
    private String              promoCode;
}
