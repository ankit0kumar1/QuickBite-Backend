// dto/OrderItemResponse.java
package com.quickbite.order.dto;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItemResponse {
    private Integer orderItemId;
    private Integer menuItemId;
    private String  name;
    private Double  price;
    private Integer quantity;
    private Double  subtotal;
    private String  customization;
}