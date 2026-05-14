// dto/AddItemRequest.java
package com.quickbite.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddItemRequest {

    @NotNull(message = "Restaurant ID is required")
    private Integer restaurantId;

    @NotNull(message = "Menu item ID is required")
    private Integer menuItemId;

    @NotNull(message = "Item name is required")
    private String name;

    @NotNull(message = "Price is required")
    private Double price;

    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity = 1;

    private String customization;
}