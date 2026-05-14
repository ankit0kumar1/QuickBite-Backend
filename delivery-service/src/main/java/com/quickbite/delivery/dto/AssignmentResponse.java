// dto/AssignmentResponse.java
package com.quickbite.delivery.dto;

import com.quickbite.delivery.entity
        .DeliveryAssignment.DeliveryStatus;
import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AssignmentResponse {
    private Integer        assignmentId;
    private Integer        orderId;
    private Integer        agentId;
    private Integer        customerId;
    private Integer        restaurantId;
    private DeliveryStatus status;
    private String         deliveryAddress;
    private LocalDateTime  assignedAt;
    private LocalDateTime  pickedUpAt;
    private LocalDateTime  deliveredAt;
    private LocalDateTime  createdAt;

    // Agent info for live tracking
    private Double  agentLatitude;
    private Double  agentLongitude;
    private String  agentName;
    private String  agentPhone;
    private LocalDateTime locationUpdatedAt;

    // Route points
    private String  restaurantName;
    private Double  restaurantLatitude;
    private Double  restaurantLongitude;
    private Double  deliveryLatitude;
    private Double  deliveryLongitude;
}
