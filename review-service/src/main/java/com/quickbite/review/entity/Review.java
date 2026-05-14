// entity/Review.java
package com.quickbite.review.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(
    name = "reviews",
    uniqueConstraints = {
        // One review per order — enforced at DB level
        @UniqueConstraint(
            columnNames = {"order_id"},
            name        = "uk_review_order"
        )
    }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer reviewId;

    // Unique — one review per order
    @Column(name = "order_id",
            nullable = false, unique = true)
    private Integer orderId;

    @Column(nullable = false)
    private Integer customerId;

    @Column(nullable = false)
    private Integer restaurantId;

    // Optional — if delivery agent assigned
    private Integer agentId;

    // Food quality rating 1-5
    @Column(nullable = false)
    private Integer foodRating;

    // Delivery experience rating 1-5
    // Null if no delivery agent
    private Integer deliveryRating;

    private String comment;

    @Column(nullable = false)
    private LocalDate reviewDate;

    // Admin can verify/moderate
    @Column(nullable = false)
    @Builder.Default
    private Boolean isVerified = false;

    @PrePersist
    protected void onCreate() {
        this.reviewDate = LocalDate.now();
    }
}
