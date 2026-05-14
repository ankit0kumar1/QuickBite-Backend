// repository/RestaurantRepository.java
package com.quickbite.restaurant.repository;

import com.quickbite.restaurant.entity.Restaurant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RestaurantRepository
        extends JpaRepository<Restaurant, Integer> {

    List<Restaurant> findByOwnerId(Integer ownerId);

    List<Restaurant> findByCuisineIgnoreCase(String cuisine);

    List<Restaurant> findByCityIgnoreCase(String city);

    List<Restaurant> findByIsOpenAndIsApproved(
            Boolean isOpen, Boolean isApproved);

    List<Restaurant> findByNameContainingIgnoreCase(String name);

    List<Restaurant> findByIsApproved(Boolean isApproved);

    // Haversine formula for nearby restaurants
    @Query(value = """
        SELECT * FROM restaurants r
        WHERE r.is_approved = true
        AND r.is_open = true
        AND (
            6371 * acos(
                cos(radians(:lat)) *
                cos(radians(r.latitude)) *
                cos(radians(r.longitude) - radians(:lng)) +
                sin(radians(:lat)) *
                sin(radians(r.latitude))
            )
        ) <= :radius
        ORDER BY (
            6371 * acos(
                cos(radians(:lat)) *
                cos(radians(r.latitude)) *
                cos(radians(r.longitude) - radians(:lng)) +
                sin(radians(:lat)) *
                sin(radians(r.latitude))
            )
        ) ASC
        """, nativeQuery = true)
    List<Restaurant> findNearbyRestaurants(
            @Param("lat")    double latitude,
            @Param("lng")    double longitude,
            @Param("radius") double radiusKm
    );
}