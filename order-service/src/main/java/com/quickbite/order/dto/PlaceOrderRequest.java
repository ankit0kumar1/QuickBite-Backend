// dto/PlaceOrderRequest.java
package com.quickbite.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

@Data
public class PlaceOrderRequest {

    @NotNull(message = "Restaurant ID is required")
    private Integer restaurantId;

    @NotEmpty(message = "Order items cannot be empty")
    private List<CartItemDto> items;

    @NotNull(message = "Total amount is required")
    private Double totalAmount;

    private Double  discountAmount  = 0.0;

    @NotNull(message = "Final amount is required")
    private Double  finalAmount;

    @NotBlank(message = "Payment mode is required")
    private String  modeOfPayment;  // COD, CARD, UPI, WALLET

    @NotBlank(message = "Delivery address is required")
    private String  deliveryAddress;

    @NotNull(message = "Delivery latitude is required")
    private Double  deliveryLatitude;

    @NotNull(message = "Delivery longitude is required")
    private Double  deliveryLongitude;

    private String  specialInstructions;
    private String  promoCode;
}
