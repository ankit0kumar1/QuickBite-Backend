// service/ReviewService.java
package com.quickbite.review.service;

import com.quickbite.review.dto.*;
import java.util.List;

public interface ReviewService {

    ReviewResponse addReview(
            Integer customerId,
            ReviewRequest request);

    ReviewResponse getByReviewId(Integer reviewId);

    List<ReviewResponse> getByRestaurant(
            Integer restaurantId);

    List<ReviewResponse> getByCustomer(
            Integer customerId);

    ReviewResponse getByOrder(Integer orderId);

    List<ReviewResponse> getByAgent(Integer agentId);

    ReviewResponse updateReview(
            Integer reviewId,
            Integer customerId,
            ReviewRequest request);

    void deleteReview(Integer reviewId);

    AverageRatingResponse getAvgFoodRating(
            Integer restaurantId);

    AverageRatingResponse getAvgDeliveryRating(
            Integer agentId);

    List<ReviewResponse> getAllReviews();

    ReviewResponse verifyReview(Integer reviewId);
}