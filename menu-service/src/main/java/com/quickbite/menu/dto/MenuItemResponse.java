// dto/MenuItemResponse.java
package com.quickbite.menu.dto;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MenuItemResponse {
    private Integer itemId;
    private Integer restaurantId;
    private Integer categoryId;
    private String  name;
    private String  description;
    private Double  price;
    private Double  discountedPrice;
    private String  imageUrl;
    private Boolean isVeg;
    private Boolean isAvailable;
    private Double  rating;
    private Integer calories;
    private String  tags;
}