// dto/UpdateQuantityRequest.java
package com.quickbite.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateQuantityRequest {

    @NotNull
    private Integer menuItemId;

    @Min(value = 0, message = "Quantity cannot be negative")
    private Integer quantity;  // 0 = remove item
}