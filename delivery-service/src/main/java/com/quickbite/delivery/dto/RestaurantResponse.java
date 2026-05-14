package com.quickbite.delivery.dto;

import lombok.Data;

@Data
public class RestaurantResponse {
    private Integer restaurantId;
    private String name;
    private Double latitude;
    private Double longitude;
}
