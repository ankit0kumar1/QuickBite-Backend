// entity/Order.java
package com.quickbite.order.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer orderId;

    @Column(nullable = false)
    private Integer customerId;

    @Column(nullable = false)
    private Integer restaurantId;

    private Integer deliveryAgentId;

    @Column(nullable = false)
    private Double totalAmount;

    private Double discountAmount = 0.0;

    @Column(nullable = false)
    private Double finalAmount;

    @Column(nullable = false)
    private String modeOfPayment;  // COD, CARD, UPI, WALLET

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus orderStatus = OrderStatus.PLACED;

    @Column(nullable = false)
    private LocalDateTime orderDate;

    private LocalDateTime estimatedDelivery;

    @Column(nullable = false)
    private String deliveryAddress;

    private Double deliveryLatitude;
    private Double deliveryLongitude;

    private String specialInstructions;
    private String promoCode;

    @OneToMany(mappedBy     = "order",
               cascade      = CascadeType.ALL,
               orphanRemoval = true,
               fetch        = FetchType.EAGER)
    @Builder.Default
    private List<OrderItem> orderItems = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.orderDate = LocalDateTime.now();
        this.estimatedDelivery =
            LocalDateTime.now().plusMinutes(45);
    }

    public enum OrderStatus {
        PLACED,
        CONFIRMED,
        PREPARING,
        PICKED_UP,
        DELIVERED,
        CANCELLED
    }
}
