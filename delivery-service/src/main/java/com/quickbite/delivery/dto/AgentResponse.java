// dto/AgentResponse.java
package com.quickbite.delivery.dto;

import com.quickbite.delivery.entity.DeliveryAgent.AgentStatus;
import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AgentResponse {
    private Integer     agentId;
    private Integer     userId;
    private String      fullName;
    private String      phone;
    private String      vehicleType;
    private String      vehicleNumber;
    private String  licenseNumber;  // ← ADD
    private AgentStatus status;
    private Double      currentLatitude;
    private Double      currentLongitude;
    private LocalDateTime locationUpdatedAt;
    private Boolean     isActive;
    private Boolean     isVerified;
    private Double      avgRating;
    private Integer     totalDeliveries;
    private LocalDateTime createdAt;
}