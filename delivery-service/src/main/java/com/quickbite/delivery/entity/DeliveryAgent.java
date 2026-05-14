// entity/DeliveryAgent.java
package com.quickbite.delivery.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "delivery_agents")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryAgent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer agentId;

    // References userId in auth-service
    @Column(nullable = false, unique = true)
    private Integer userId;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String phone;

    private String vehicleType;    // BIKE, SCOOTER, CYCLE
    private String vehicleNumber;
    
    private String licenseNumber;
    
   

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AgentStatus status;

    // Live GPS location
    private Double currentLatitude;
    private Double currentLongitude;
    private LocalDateTime locationUpdatedAt;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isVerified = false;

    @Column(nullable = false)
    @Builder.Default
    private Double avgRating = 0.0;

    @Builder.Default
    private Integer totalDeliveries = 0;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = AgentStatus.OFFLINE;
        }
    }

    public enum AgentStatus {
        ONLINE,   // available for assignment
        OFFLINE,  // not working
        BUSY      // currently on a delivery
    }
}
