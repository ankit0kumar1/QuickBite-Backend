package com.quickbite.delivery.client;

import com.quickbite.delivery.dto.RestaurantResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
    name = "restaurant-service",
    url = "${clients.restaurant-service.url:http://localhost:8082}")
public interface RestaurantServiceClient {

    @GetMapping("/api/v1/restaurants/{id}")
    RestaurantResponse getById(@PathVariable Integer id);
}
