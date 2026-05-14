// dto/RestaurantResponse.java
package com.quickbite.restaurant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RestaurantResponse {

    private Integer restaurantId;
    private Integer ownerId;
    private String  name;
    private String  description;
    private String  cuisine;
    private String  address;
    private String  city;
    private Double  latitude;
    private Double  longitude;
    private String  phone;
    private Double  avgRating;
    private Boolean isOpen;
    private Boolean isApproved;
    private Double  deliveryRadius;
    private Double  minOrderAmount;
    private Integer estimatedDeliveryMin;
    private String  imageUrl;
    private String  openingHours;
    private LocalDateTime createdAt;
}