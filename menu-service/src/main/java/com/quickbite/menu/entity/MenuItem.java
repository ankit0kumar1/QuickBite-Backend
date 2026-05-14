// entity/MenuItem.java
package com.quickbite.menu.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "menu_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer itemId;

    @Column(nullable = false)
    private Integer restaurantId;

    @Column(nullable = false)
    private Integer categoryId;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private Double price;

    private Double discountedPrice;

    private String imageUrl;

    @Column(nullable = false)
    private Boolean isVeg = true;

    @Column(nullable = false)
    private Boolean isAvailable = true;

    private Double rating = 0.0;
    private Integer calories;
    private String tags;          // comma-separated e.g. "spicy,popular"
}