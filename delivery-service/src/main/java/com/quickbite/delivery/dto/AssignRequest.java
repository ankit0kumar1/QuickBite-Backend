// dto/AssignRequest.java
package com.quickbite.delivery.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignRequest {

    @NotNull(message = "orderId is required")
    private Integer orderId;

    @NotNull(message = "customerId is required")
    private Integer customerId;

    @NotNull(message = "restaurantId is required")
    private Integer restaurantId;

    @NotNull(message = "deliveryAddress is required")
    private String deliveryAddress;
}