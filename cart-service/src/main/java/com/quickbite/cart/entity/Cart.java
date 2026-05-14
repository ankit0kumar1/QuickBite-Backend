// entity/Cart.java
package com.quickbite.cart.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "carts")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer cartId;

    // One cart per customer
    @Column(nullable = false, unique = true)
    private Integer customerId;

    // All items must be from this restaurant
    private Integer restaurantId;

    @Column(nullable = false)
    @Builder.Default
    private Double totalPrice = 0.0;

    // Promo code applied
    private String  promoCode;
    @Builder.Default
    private Double  discountAmount = 0.0;
    @Builder.Default
    private Double  finalPrice     = 0.0;

    @OneToMany(mappedBy    = "cart",
               cascade     = CascadeType.ALL,
               orphanRemoval = true,
               fetch       = FetchType.EAGER)
    @Builder.Default
    private List<CartItem> items = new ArrayList<>();
}
