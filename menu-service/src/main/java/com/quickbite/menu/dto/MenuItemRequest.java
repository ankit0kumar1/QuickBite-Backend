// dto/MenuItemRequest.java
package com.quickbite.menu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MenuItemRequest {

    @NotNull(message = "Restaurant ID is required")
    private Integer restaurantId;

    @NotNull(message = "Category ID is required")
    private Integer categoryId;

    @NotBlank(message = "Item name is required")
    private String name;

    private String  description;

    @NotNull(message = "Price is required")
    private Double  price;

    private Double  discountedPrice;
    private String  imageUrl;
    private Boolean isVeg        = true;
    private Boolean isAvailable  = true;
    private Integer calories;
    private String  tags;
}