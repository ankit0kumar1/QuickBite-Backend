// dto/CartItemDto.java
// Used inside PlaceOrderRequest to receive cart items
package com.quickbite.order.dto;

import lombok.Data;

@Data
public class CartItemDto {
    private Integer menuItemId;
    private String  name;
    private Double  price;
    private Integer quantity;
    private String  customization;
}