// entity/MenuCategory.java
package com.quickbite.menu.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "menu_categories")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer categoryId;

    @Column(nullable = false)
    private Integer restaurantId;

    @Column(nullable = false)
    private String name;           // e.g. Starters, Main Course

    private String description;
    private String imageUrl;

    @Column(nullable = false)
    private Integer displayOrder = 0;  // for sorting
}