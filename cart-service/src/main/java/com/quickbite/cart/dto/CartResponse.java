// dto/CartResponse.java
package com.quickbite.cart.dto;

import lombok.*;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CartResponse {
	private Integer cartId;
	private Integer customerId;
	private Integer restaurantId;
	private List<CartItemResponse> items;
	private Double totalPrice;
	private String promoCode;
	private Double discountAmount;
	private Double finalPrice;
	private Integer totalItems;
}