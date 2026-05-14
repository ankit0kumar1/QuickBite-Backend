// dto/ReviewRequest.java
package com.quickbite.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewRequest {

    @NotNull(message = "Order ID is required")
    private Integer orderId;

    @NotNull(message = "Restaurant ID is required")
    private Integer restaurantId;

    // Optional — delivery agent
    private Integer agentId;

    @NotNull(message = "Food rating is required")
    @Min(value = 1, message = "Rating must be at least 1")
    @Max(value = 5, message = "Rating must be at most 5")
    private Integer foodRating;

    @Min(value = 1, message = "Rating must be at least 1")
    @Max(value = 5, message = "Rating must be at most 5")
    private Integer deliveryRating;

    private String comment;
}