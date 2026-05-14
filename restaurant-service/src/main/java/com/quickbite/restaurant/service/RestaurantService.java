// service/RestaurantService.java
package com.quickbite.restaurant.service;

import com.quickbite.restaurant.dto.RestaurantRequest;
import com.quickbite.restaurant.dto.RestaurantResponse;

import java.util.List;

public interface RestaurantService {

    RestaurantResponse register(
            RestaurantRequest request, Integer ownerId);

    RestaurantResponse getById(Integer id);

    List<RestaurantResponse> getByOwner(Integer ownerId);

    List<RestaurantResponse> getByCity(String city);

    List<RestaurantResponse> getByCuisine(String cuisine);

    List<RestaurantResponse> searchByName(String name);

    List<RestaurantResponse> getNearby(
            double lat, double lng, double radius);

    List<RestaurantResponse> getAllApproved();

    List<RestaurantResponse> getPendingApproval();

    RestaurantResponse approve(Integer id);

    RestaurantResponse toggleOpen(Integer id);

    RestaurantResponse update(
            Integer id, RestaurantRequest request);

    void delete(Integer id);

    RestaurantResponse updateRating(
            Integer id, double newRating);
}