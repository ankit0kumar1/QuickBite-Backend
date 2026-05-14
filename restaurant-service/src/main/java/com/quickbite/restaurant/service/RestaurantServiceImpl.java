// service/RestaurantServiceImpl.java
package com.quickbite.restaurant.service;

import com.quickbite.restaurant.client.NotificationServiceClient;
import com.quickbite.restaurant.dto.NotificationRequest;
import com.quickbite.restaurant.dto.RestaurantRequest;
import com.quickbite.restaurant.dto.RestaurantResponse;
import com.quickbite.restaurant.entity.Restaurant;
import com.quickbite.restaurant.repository.RestaurantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RestaurantServiceImpl implements RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final NotificationServiceClient notificationClient;

    @Value("${quickbite.admin.user-id:15}")
    private Integer adminUserId;

    @Override
    public RestaurantResponse register(
            RestaurantRequest request, Integer ownerId) {

        Restaurant restaurant = Restaurant.builder()
                .ownerId(ownerId)
                .name(request.getName())
                .description(request.getDescription())
                .cuisine(request.getCuisine())
                .address(request.getAddress())
                .city(request.getCity())
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .phone(request.getPhone())
                .deliveryRadius(request.getDeliveryRadius())
                .minOrderAmount(request.getMinOrderAmount())
                .estimatedDeliveryMin(
                    request.getEstimatedDeliveryMin())
                .imageUrl(request.getImageUrl())
                .openingHours(request.getOpeningHours())
                .avgRating(0.0)
                .isOpen(true)
                .isApproved(false)  // needs admin approval
                .build();

        Restaurant saved = restaurantRepository.save(restaurant);
        notifyAdminRestaurantRegistered(saved);
        return toResponse(saved);
    }

    @Override
    public RestaurantResponse getById(Integer id) {
        return toResponse(findById(id));
    }

    @Override
    public List<RestaurantResponse> getByOwner(Integer ownerId) {
        return restaurantRepository
                .findByOwnerId(ownerId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<RestaurantResponse> getByCity(String city) {
        return restaurantRepository
                .findByCityIgnoreCase(city)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<RestaurantResponse> getByCuisine(String cuisine) {
        return restaurantRepository
                .findByCuisineIgnoreCase(cuisine)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<RestaurantResponse> searchByName(String name) {
        return restaurantRepository
                .findByNameContainingIgnoreCase(name)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<RestaurantResponse> getNearby(
            double lat, double lng, double radius) {
        return restaurantRepository
                .findNearbyRestaurants(lat, lng, radius)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<RestaurantResponse> getAllApproved() {
        return restaurantRepository
                .findByIsApproved(true)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<RestaurantResponse> getPendingApproval() {
        return restaurantRepository
                .findByIsApproved(false)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public RestaurantResponse approve(Integer id) {
        Restaurant r = findById(id);
        r.setIsApproved(true);
        return toResponse(restaurantRepository.save(r));
    }

    @Override
    public RestaurantResponse toggleOpen(Integer id) {
        Restaurant r = findById(id);
        r.setIsOpen(!r.getIsOpen());
        return toResponse(restaurantRepository.save(r));
    }

    @Override
    public RestaurantResponse update(
            Integer id, RestaurantRequest request) {
        Restaurant r = findById(id);
        r.setName(request.getName());
        r.setDescription(request.getDescription());
        r.setCuisine(request.getCuisine());
        r.setAddress(request.getAddress());
        r.setCity(request.getCity());
        r.setLatitude(request.getLatitude());
        r.setLongitude(request.getLongitude());
        r.setPhone(request.getPhone());
        r.setDeliveryRadius(request.getDeliveryRadius());
        r.setMinOrderAmount(request.getMinOrderAmount());
        r.setEstimatedDeliveryMin(
            request.getEstimatedDeliveryMin());
        r.setImageUrl(request.getImageUrl());
        r.setOpeningHours(request.getOpeningHours());
        return toResponse(restaurantRepository.save(r));
    }

    @Override
    public void delete(Integer id) {
        restaurantRepository.delete(findById(id));
    }

    @Override
    public RestaurantResponse updateRating(
            Integer id, double newRating) {
        Restaurant r = findById(id);
        r.setAvgRating(newRating);
        return toResponse(restaurantRepository.save(r));
    }

    // Helper: find or throw
    private Restaurant findById(Integer id) {
        return restaurantRepository.findById(id)
                .orElseThrow(() ->
                    new RuntimeException(
                        "Restaurant not found with id: " + id));
    }

    private void notifyAdminRestaurantRegistered(Restaurant restaurant) {
        try {
            NotificationRequest request = NotificationRequest.builder()
                    .recipientId(adminUserId)
                    .type("PROMO")
                    .title("New Restaurant Registration")
                    .message("Restaurant \"" + restaurant.getName()
                            + "\" is waiting for approval.")
                    .channel("APP")
                    .relatedId(restaurant.getRestaurantId())
                    .relatedType("RESTAURANT")
                    .build();

            notificationClient.send(request, "ADMIN");
        } catch (Exception e) {
            log.error("Failed to notify admin about restaurantId={}: {}",
                    restaurant.getRestaurantId(), e.getMessage());
        }
    }

    // Helper: entity → response DTO
    private RestaurantResponse toResponse(Restaurant r) {
        return RestaurantResponse.builder()
                .restaurantId(r.getRestaurantId())
                .ownerId(r.getOwnerId())
                .name(r.getName())
                .description(r.getDescription())
                .cuisine(r.getCuisine())
                .address(r.getAddress())
                .city(r.getCity())
                .latitude(r.getLatitude())
                .longitude(r.getLongitude())
                .phone(r.getPhone())
                .avgRating(r.getAvgRating())
                .isOpen(r.getIsOpen())
                .isApproved(r.getIsApproved())
                .deliveryRadius(r.getDeliveryRadius())
                .minOrderAmount(r.getMinOrderAmount())
                .estimatedDeliveryMin(r.getEstimatedDeliveryMin())
                .imageUrl(r.getImageUrl())
                .openingHours(r.getOpeningHours())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
