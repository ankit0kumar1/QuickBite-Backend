// dto/AverageRatingResponse.java
package com.quickbite.review.dto;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AverageRatingResponse {
    private Integer entityId;
    private String  entityType;  // RESTAURANT or AGENT
    private Double  averageRating;
    private Long    totalReviews;
}