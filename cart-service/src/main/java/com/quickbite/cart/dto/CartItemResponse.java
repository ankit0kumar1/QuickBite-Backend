// dto/CartItemResponse.java
package com.quickbite.cart.dto;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CartItemResponse {
    private Integer itemId;
    private Integer menuItemId;
    private String  name;
    private Double  price;
    private Integer quantity;
    private Double  subtotal;
    private String  customization;
}