// repository/ReviewRepository.java
package com.quickbite.review.repository;

import com.quickbite.review.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository
        extends JpaRepository<Review, Integer> {

    List<Review> findByRestaurantId(Integer restaurantId);

    List<Review> findByCustomerId(Integer customerId);

    Optional<Review> findByOrderId(Integer orderId);

    List<Review> findByAgentId(Integer agentId);

    List<Review> findByAgentIdIsNullAndDeliveryRatingIsNotNull();

    boolean existsByOrderId(Integer orderId);

    List<Review> findByIsVerified(Boolean isVerified);

    // Average food rating for a restaurant
    @Query("SELECT AVG(r.foodRating) " +
           "FROM Review r " +
           "WHERE r.restaurantId = :restaurantId")
    Double avgFoodRatingByRestaurantId(
            @Param("restaurantId") Integer restaurantId);

    // Average delivery rating for an agent
    @Query("SELECT AVG(r.deliveryRating) " +
           "FROM Review r " +
           "WHERE r.agentId = :agentId " +
           "AND r.deliveryRating IS NOT NULL")
    Double avgDeliveryRatingByAgentId(
            @Param("agentId") Integer agentId);

    @Query("SELECT COUNT(r) " +
           "FROM Review r " +
           "WHERE r.agentId = :agentId " +
           "AND r.deliveryRating IS NOT NULL")
    Long countDeliveryRatingsByAgentId(
            @Param("agentId") Integer agentId);

    // Count reviews for a restaurant
    Long countByRestaurantId(Integer restaurantId);

    // Count reviews for an agent
    Long countByAgentId(Integer agentId);
}
