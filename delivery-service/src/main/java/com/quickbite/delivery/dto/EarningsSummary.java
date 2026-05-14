// dto/EarningsSummary.java
package com.quickbite.delivery.dto;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class EarningsSummary {
    private Integer agentId;
    private String  fullName;
    private Integer totalDeliveries;
    private Double  avgRating;
    // Estimated earnings = totalDeliveries * 20 (delivery charge payout)
    private Double  estimatedEarnings;
    private String  currentStatus;
    private Boolean isVerified;
}
