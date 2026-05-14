// service/ReviewServiceImpl.java
package com.quickbite.review.service;

import com.quickbite.review.client.DeliveryServiceClient;
import com.quickbite.review.client.OrderServiceClient;
import com.quickbite.review.client.RestaurantServiceClient;
import com.quickbite.review.dto.*;
import com.quickbite.review.entity.Review;
import com.quickbite.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository        reviewRepository;
    private final RestaurantServiceClient restaurantClient;
    private final DeliveryServiceClient   deliveryClient;
    private final OrderServiceClient      orderClient;

    @Override
    public ReviewResponse addReview(
            Integer customerId,
            ReviewRequest request) {

        // Enforce one review per order
        if (reviewRepository.existsByOrderId(
                request.getOrderId())) {
            throw new RuntimeException(
                "You have already reviewed this order");
        }

        // Validate food rating
        if (request.getFoodRating() < 1 ||
            request.getFoodRating() > 5) {
            throw new RuntimeException(
                "Food rating must be between 1 and 5");
        }

        // Validate delivery rating if provided
        if (request.getDeliveryRating() != null &&
            (request.getDeliveryRating() < 1 ||
             request.getDeliveryRating() > 5)) {
            throw new RuntimeException(
                "Delivery rating must be between 1 and 5");
        }

        Integer agentId = request.getAgentId() != null
            ? request.getAgentId()
            : resolveAgentIdFromOrder(request.getOrderId());

        Review review = Review.builder()
                .orderId(request.getOrderId())
                .customerId(customerId)
                .restaurantId(request.getRestaurantId())
                .agentId(agentId)
                .foodRating(request.getFoodRating())
                .deliveryRating(request.getDeliveryRating())
                .comment(request.getComment())
                .isVerified(false)
                .build();

        Review saved = reviewRepository.save(review);

        // ── Push updated avg rating → restaurant-service ──────────
        syncRestaurantRating(request.getRestaurantId());
        syncAgentRating(agentId);

        return toResponse(saved);
    }

    @Override
    public ReviewResponse getByReviewId(Integer reviewId) {
        return toResponse(findById(reviewId));
    }

    @Override
    public List<ReviewResponse> getByRestaurant(
            Integer restaurantId) {
        return reviewRepository
            .findByRestaurantId(restaurantId)
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<ReviewResponse> getByCustomer(
            Integer customerId) {
        return reviewRepository
            .findByCustomerId(customerId)
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public ReviewResponse getByOrder(Integer orderId) {
        return toResponse(
            reviewRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException(
                    "Review not found for order: "
                    + orderId))
        );
    }

    @Override
    public List<ReviewResponse> getByAgent(
            Integer agentId) {
        return reviewRepository
            .findByAgentId(agentId)
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public ReviewResponse updateReview(
            Integer reviewId,
            Integer customerId,
            ReviewRequest request) {

        Review review = findById(reviewId);

        // Only the review author can update
        if (!review.getCustomerId().equals(customerId)) {
            throw new RuntimeException(
                "Unauthorized: not your review");
        }

        Integer previousAgentId = review.getAgentId();
        Integer agentId = request.getAgentId() != null
            ? request.getAgentId()
            : resolveAgentIdFromOrder(request.getOrderId());

        review.setAgentId(agentId);
        review.setFoodRating(request.getFoodRating());
        review.setDeliveryRating(request.getDeliveryRating());
        review.setComment(request.getComment());

        Review saved = reviewRepository.save(review);

        // ── Keep restaurant rating in sync ─────────────────────────
        syncRestaurantRating(saved.getRestaurantId());
        syncAgentRating(saved.getAgentId());
        if (previousAgentId != null && !previousAgentId.equals(saved.getAgentId())) {
            syncAgentRating(previousAgentId);
        }

        return toResponse(saved);
    }

    @Override
    public void deleteReview(Integer reviewId) {
        Review review = findById(reviewId);
        Integer restaurantId = review.getRestaurantId();
        Integer agentId = review.getAgentId();

        reviewRepository.delete(review);
        syncRestaurantRating(restaurantId);
        syncAgentRating(agentId);
    }

    @Override
    public AverageRatingResponse getAvgFoodRating(
            Integer restaurantId) {

        Double avg = reviewRepository
            .avgFoodRatingByRestaurantId(restaurantId);

        Long count = reviewRepository
            .countByRestaurantId(restaurantId);

        return AverageRatingResponse.builder()
                .entityId(restaurantId)
                .entityType("RESTAURANT")
                .averageRating(avg != null
                    ? Math.round(avg * 10.0) / 10.0 : 0.0)
                .totalReviews(count)
                .build();
    }

    @Override
    public AverageRatingResponse getAvgDeliveryRating(
            Integer agentId) {

        backfillMissingAgentIds(agentId);

        Double avg = reviewRepository
            .avgDeliveryRatingByAgentId(agentId);

        Long count = reviewRepository
            .countDeliveryRatingsByAgentId(agentId);

        return AverageRatingResponse.builder()
                .entityId(agentId)
                .entityType("AGENT")
                .averageRating(avg != null
                    ? Math.round(avg * 10.0) / 10.0 : 0.0)
                .totalReviews(count)
                .build();
    }

    @Override
    public List<ReviewResponse> getAllReviews() {
        return reviewRepository.findAll()
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public ReviewResponse verifyReview(Integer reviewId) {
        Review review = findById(reviewId);
        review.setIsVerified(true);
        return toResponse(reviewRepository.save(review));
    }

    // ─── Helpers ─────────────────────────────────────────────────

    private Review findById(Integer id) {
        return reviewRepository.findById(id)
            .orElseThrow(() -> new RuntimeException(
                "Review not found: " + id));
    }

    /**
     * Recalculate avg food rating for a restaurant and push it
     * to the restaurant-service via Feign. Wrapped in try-catch
     * so a restaurant-service failure never breaks the review save.
     */
    private void syncRestaurantRating(Integer restaurantId) {
        if (restaurantId == null) return;
        try {
            Double avg = reviewRepository
                .avgFoodRatingByRestaurantId(restaurantId);
            double rating = (avg != null)
                ? Math.round(avg * 10.0) / 10.0
                : 0.0;
            restaurantClient.updateRating(restaurantId, rating);
            log.info("Synced avgRating={} for restaurantId={}",
                rating, restaurantId);
        } catch (Exception ex) {
            log.warn("Could not sync rating to restaurant-service: {}",
                ex.getMessage());
        }
    }

    /**
     * Recalculate avg delivery rating for an agent and push it
     * to delivery-service. Wrapped in try-catch so a delivery-service
     * failure never breaks the review save.
     */
    private void syncAgentRating(Integer agentId) {
        if (agentId == null) return;
        try {
            Double avg = reviewRepository
                .avgDeliveryRatingByAgentId(agentId);
            double rating = (avg != null)
                ? Math.round(avg * 10.0) / 10.0
                : 0.0;
            deliveryClient.updateAgentRating(agentId, rating);
            log.info("Synced avgRating={} for agentId={}",
                rating, agentId);
        } catch (Exception ex) {
            log.warn("Could not sync rating to delivery-service: {}",
                ex.getMessage());
        }
    }

    private Integer resolveAgentIdFromOrder(Integer orderId) {
        if (orderId == null) return null;
        try {
            Map<String, Object> order = orderClient.getById(orderId);
            return asInteger(order.get("deliveryAgentId"));
        } catch (Exception ex) {
            log.warn("Could not resolve delivery agent for orderId={}: {}",
                orderId, ex.getMessage());
            return null;
        }
    }

    private Integer asInteger(Object value) {
        if (value instanceof Integer integer) {
            return integer;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Integer.valueOf(text);
        }
        return null;
    }

    private void backfillMissingAgentIds(Integer requestedAgentId) {
        if (requestedAgentId == null) return;
        try {
            List<Review> missingAgentReviews = reviewRepository
                .findByAgentIdIsNullAndDeliveryRatingIsNotNull();

            boolean changed = false;
            for (Review review : missingAgentReviews) {
                Integer resolvedAgentId = resolveAgentIdFromOrder(review.getOrderId());
                if (requestedAgentId.equals(resolvedAgentId)) {
                    review.setAgentId(resolvedAgentId);
                    reviewRepository.save(review);
                    changed = true;
                }
            }

            if (changed) {
                syncAgentRating(requestedAgentId);
            }
        } catch (Exception ex) {
            log.warn("Could not backfill agent ids for rating: {}",
                ex.getMessage());
        }
    }

    private ReviewResponse toResponse(Review r) {
        return ReviewResponse.builder()
                .reviewId(r.getReviewId())
                .orderId(r.getOrderId())
                .customerId(r.getCustomerId())
                .restaurantId(r.getRestaurantId())
                .agentId(r.getAgentId())
                .foodRating(r.getFoodRating())
                .deliveryRating(r.getDeliveryRating())
                .comment(r.getComment())
                .reviewDate(r.getReviewDate())
                .isVerified(r.getIsVerified())
                .build();
    }
}
