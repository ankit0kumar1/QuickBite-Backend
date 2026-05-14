// review-service/client/RestaurantServiceClient.java
package com.quickbite.review.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "restaurant-service")
public interface RestaurantServiceClient {

    // Update avg rating after review
    @PutMapping("/api/v1/restaurants/{id}/rating")
    void updateRating(
        @PathVariable Integer id,
        @RequestParam double rating
    );
}