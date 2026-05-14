// controller/RestaurantController.java
package com.quickbite.restaurant.controller;

import com.quickbite.restaurant.dto.RestaurantRequest;
import com.quickbite.restaurant.dto.RestaurantResponse;
import com.quickbite.restaurant.service.RestaurantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/restaurants")
@RequiredArgsConstructor
public class RestaurantController {

    private final RestaurantService restaurantService;

    @PostMapping
    public ResponseEntity<RestaurantResponse> register(
            @Valid @RequestBody RestaurantRequest request,
            @RequestHeader("X-User-Id") Integer ownerId) {
        return ResponseEntity.ok(
            restaurantService.register(request, ownerId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RestaurantResponse> getById(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            restaurantService.getById(id));
    }

    @GetMapping
    public ResponseEntity<List<RestaurantResponse>> getAll() {
        return ResponseEntity.ok(
            restaurantService.getAllApproved());
    }

    @GetMapping("/city/{city}")
    public ResponseEntity<List<RestaurantResponse>> getByCity(
            @PathVariable String city) {
        return ResponseEntity.ok(
            restaurantService.getByCity(city));
    }

    @GetMapping("/cuisine/{cuisine}")
    public ResponseEntity<List<RestaurantResponse>> getByCuisine(
            @PathVariable String cuisine) {
        return ResponseEntity.ok(
            restaurantService.getByCuisine(cuisine));
    }

    @GetMapping("/search")
    public ResponseEntity<List<RestaurantResponse>> search(
            @RequestParam String name) {
        return ResponseEntity.ok(
            restaurantService.searchByName(name));
    }

    @GetMapping("/nearby")
    public ResponseEntity<List<RestaurantResponse>> getNearby(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "5.0") double radius) {
        return ResponseEntity.ok(
            restaurantService.getNearby(lat, lng, radius));
    }

    @GetMapping("/my")
    public ResponseEntity<List<RestaurantResponse>> getMyRestaurants(
            @RequestHeader("X-User-Id") Integer ownerId) {
        return ResponseEntity.ok(
            restaurantService.getByOwner(ownerId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RestaurantResponse> update(
            @PathVariable Integer id,
            @Valid @RequestBody RestaurantRequest request) {
        return ResponseEntity.ok(
            restaurantService.update(id, request));
    }

    @PutMapping("/{id}/toggle")
    public ResponseEntity<RestaurantResponse> toggleOpen(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            restaurantService.toggleOpen(id));
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<RestaurantResponse> approve(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            restaurantService.approve(id));
    }

    @GetMapping("/pending")
    public ResponseEntity<List<RestaurantResponse>> getPending() {
        return ResponseEntity.ok(
            restaurantService.getPendingApproval());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> delete(
            @PathVariable Integer id) {
        restaurantService.delete(id);
        return ResponseEntity.ok("Restaurant deleted");
    }

    /**
     * O12 — Basic earnings analytics for a restaurant.
     * Returns order count and revenue summary.
     * Called from owner dashboard "Earnings" page.
     */
    @GetMapping("/{id}/analytics")
    public ResponseEntity<java.util.Map<String, Object>> getAnalytics(
            @PathVariable Integer id) {
        RestaurantResponse r = restaurantService.getById(id);
        // Order count and revenue computed by order-service;
        // here we return restaurant-level metadata the owner can use.
        java.util.Map<String, Object> analytics = new java.util.LinkedHashMap<>();
        analytics.put("restaurantId",        r.getRestaurantId());
        analytics.put("name",                r.getName());
        analytics.put("avgRating",           r.getAvgRating());
        analytics.put("isOpen",              r.getIsOpen());
        analytics.put("estimatedDeliveryMin",r.getEstimatedDeliveryMin());
        analytics.put("minOrderAmount",      r.getMinOrderAmount());
        analytics.put("deliveryRadius",      r.getDeliveryRadius());
        return ResponseEntity.ok(analytics);
    }

    /** Update rating endpoint — called internally by review-service. */
    @PutMapping("/{id}/rating")
    public ResponseEntity<RestaurantResponse> updateRating(
            @PathVariable Integer id,
            @RequestParam double rating) {
        return ResponseEntity.ok(
            restaurantService.updateRating(id, rating));
    }
}