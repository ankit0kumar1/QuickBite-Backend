package com.quickbite.order.dto;

import lombok.Data;

@Data
public class RestaurantResponse {
    private Integer restaurantId;
    private Integer ownerId;
    private String name;
}
