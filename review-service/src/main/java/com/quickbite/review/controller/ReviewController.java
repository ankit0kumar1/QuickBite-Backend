// controller/ReviewController.java
package com.quickbite.review.controller;

import com.quickbite.review.dto.*;
import com.quickbite.review.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    // POST /api/v1/reviews
    // Customer submits a review
    @PostMapping
    public ResponseEntity<ReviewResponse> addReview(
            @Valid @RequestBody ReviewRequest request,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            reviewService.addReview(customerId, request));
    }

    // GET /api/v1/reviews/{id}
    @GetMapping("/{id}")
    public ResponseEntity<ReviewResponse> getById(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            reviewService.getByReviewId(id));
    }

    // GET /api/v1/reviews/restaurant/{restaurantId}
    @GetMapping("/restaurant/{restaurantId}")
    public ResponseEntity<List<ReviewResponse>>
            getByRestaurant(
                @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            reviewService.getByRestaurant(restaurantId));
    }

    // GET /api/v1/reviews/my
    @GetMapping("/my")
    public ResponseEntity<List<ReviewResponse>> getMyReviews(
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            reviewService.getByCustomer(customerId));
    }

    // GET /api/v1/reviews/order/{orderId}
    @GetMapping("/order/{orderId}")
    public ResponseEntity<ReviewResponse> getByOrder(
            @PathVariable Integer orderId) {
        return ResponseEntity.ok(
            reviewService.getByOrder(orderId));
    }

    // GET /api/v1/reviews/agent/{agentId}
    @GetMapping("/agent/{agentId}")
    public ResponseEntity<List<ReviewResponse>> getByAgent(
            @PathVariable Integer agentId) {
        return ResponseEntity.ok(
            reviewService.getByAgent(agentId));
    }

    // PUT /api/v1/reviews/{id}
    @PutMapping("/{id}")
    public ResponseEntity<ReviewResponse> updateReview(
            @PathVariable Integer id,
            @Valid @RequestBody ReviewRequest request,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            reviewService.updateReview(
                id, customerId, request));
    }

    // DELETE /api/v1/reviews/{id}
    // Admin moderation
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteReview(
            @PathVariable Integer id) {
        reviewService.deleteReview(id);
        return ResponseEntity.ok("Review deleted");
    }

    // GET /api/v1/reviews/avg/restaurant/{restaurantId}
    @GetMapping("/avg/restaurant/{restaurantId}")
    public ResponseEntity<AverageRatingResponse>
            getAvgFoodRating(
                @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            reviewService.getAvgFoodRating(restaurantId));
    }

    // GET /api/v1/reviews/avg/agent/{agentId}
    @GetMapping("/avg/agent/{agentId}")
    public ResponseEntity<AverageRatingResponse>
            getAvgDeliveryRating(
                @PathVariable Integer agentId) {
        return ResponseEntity.ok(
            reviewService.getAvgDeliveryRating(agentId));
    }

    // GET /api/v1/reviews/all
    // Admin — get all reviews
    @GetMapping("/all")
    public ResponseEntity<List<ReviewResponse>> getAllReviews() {
        return ResponseEntity.ok(
            reviewService.getAllReviews());
    }

    // PUT /api/v1/reviews/{id}/verify
    // Admin — verify a review
    @PutMapping("/{id}/verify")
    public ResponseEntity<ReviewResponse> verifyReview(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            reviewService.verifyReview(id));
    }
}