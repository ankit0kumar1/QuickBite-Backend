// dto/ReviewResponse.java
package com.quickbite.review.dto;

import lombok.*;
import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReviewResponse {
    private Integer   reviewId;
    private Integer   orderId;
    private Integer   customerId;
    private Integer   restaurantId;
    private Integer   agentId;
    private Integer   foodRating;
    private Integer   deliveryRating;
    private String    comment;
    private LocalDate reviewDate;
    private Boolean   isVerified;
}