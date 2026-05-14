// entity/Restaurant.java
package com.quickbite.restaurant.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "restaurants")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Restaurant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer restaurantId;

    // Owner reference (from auth-service)
    @Column(nullable = false)
    private Integer ownerId;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private String cuisine;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private String city;

    // Geo-location for nearby search
    private Double latitude;
    private Double longitude;

    private String phone;

    @Column(nullable = false)
    @Builder.Default
    private Double avgRating = 0.0;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isOpen = true;

    // Requires admin approval before visible
    @Column(nullable = false)
    @Builder.Default
    private Boolean isApproved = false;

    @Builder.Default
    private Double deliveryRadius = 5.0;    // km
    @Builder.Default
    private Double minOrderAmount = 0.0;
    @Builder.Default
    private Integer estimatedDeliveryMin = 30;

    private String imageUrl;
    private String openingHours;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
