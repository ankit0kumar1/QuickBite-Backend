// entity/DeliveryAssignment.java
package com.quickbite.delivery.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "delivery_assignments")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer assignmentId;

    // One assignment per order
    @Column(nullable = false, unique = true)
    private Integer orderId;

    @Column(nullable = false)
    private Integer agentId;

    @Column(nullable = false)
    private Integer customerId;

    @Column(nullable = false)
    private Integer restaurantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryStatus status;

    // Delivery address snapshot
    @Column(nullable = false)
    private String deliveryAddress;

    // Timestamps for each stage
    private LocalDateTime assignedAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime deliveredAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt  = LocalDateTime.now();
        this.assignedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = DeliveryStatus.ASSIGNED;
        }
    }

    public enum DeliveryStatus {
        ASSIGNED,   // agent assigned, heading to restaurant
        PICKED_UP,  // agent picked up food
        DELIVERED,  // order delivered to customer
        FAILED      // delivery failed
    }
}