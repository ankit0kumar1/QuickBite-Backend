package com.quickbite.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.review.client.DeliveryServiceClient;
import com.quickbite.review.client.OrderServiceClient;
import com.quickbite.review.client.RestaurantServiceClient;
import com.quickbite.review.dto.AverageRatingResponse;
import com.quickbite.review.dto.ReviewRequest;
import com.quickbite.review.dto.ReviewResponse;
import com.quickbite.review.entity.Review;
import com.quickbite.review.repository.ReviewRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private RestaurantServiceClient restaurantClient;

    @Mock
    private DeliveryServiceClient deliveryClient;

    @Mock
    private OrderServiceClient orderClient;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    @Test
    void addReviewRejectsDuplicateOrderReview() {
        ReviewRequest request = request();
        when(reviewRepository.existsByOrderId(55)).thenReturn(true);

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> reviewService.addReview(7, request));

        assertThat(error.getMessage()).contains("already reviewed");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void addReviewSavesAndSyncsRestaurantRating() {
        ReviewRequest request = request();
        Review saved = review();
        saved.setReviewId(90);

        when(reviewRepository.existsByOrderId(55)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenReturn(saved);
        when(reviewRepository.avgFoodRatingByRestaurantId(41)).thenReturn(4.25);
        when(reviewRepository.avgDeliveryRatingByAgentId(12)).thenReturn(4.75);

        ReviewResponse response = reviewService.addReview(7, request);

        assertEquals(90, response.getReviewId());
        verify(restaurantClient).updateRating(41, 4.3);
        verify(deliveryClient).updateAgentRating(12, 4.8);
    }

    @Test
    void addReviewRejectsInvalidFoodRating() {
        ReviewRequest request = request();
        request.setFoodRating(0);
        when(reviewRepository.existsByOrderId(55)).thenReturn(false);

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> reviewService.addReview(7, request));

        assertThat(error.getMessage()).contains("Food rating");
    }

    @Test
    void updateReviewRejectsNonOwner() {
        Review existing = review();
        existing.setCustomerId(99);

        when(reviewRepository.findById(90)).thenReturn(Optional.of(existing));

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> reviewService.updateReview(90, 7, request()));

        assertThat(error.getMessage()).contains("Unauthorized");
    }

    @Test
    void updateReviewCopiesEditableFieldsAndSyncsRating() {
        Review existing = review();
        ReviewRequest update = request();
        update.setFoodRating(5);
        update.setDeliveryRating(4);
        update.setComment("Updated");

        when(reviewRepository.findById(90)).thenReturn(Optional.of(existing));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewRepository.avgFoodRatingByRestaurantId(41)).thenReturn(4.8);
        when(reviewRepository.avgDeliveryRatingByAgentId(12)).thenReturn(4.2);

        ReviewResponse response = reviewService.updateReview(90, 7, update);

        assertEquals(5, response.getFoodRating());
        assertEquals("Updated", response.getComment());
        verify(restaurantClient).updateRating(41, 4.8);
        verify(deliveryClient).updateAgentRating(12, 4.2);
    }

    @Test
    void queryMethodsMapRepositoryResults() {
        Review review = review();
        when(reviewRepository.findById(90)).thenReturn(Optional.of(review));
        when(reviewRepository.findByRestaurantId(41)).thenReturn(List.of(review));
        when(reviewRepository.findByCustomerId(7)).thenReturn(List.of(review));
        when(reviewRepository.findByOrderId(55)).thenReturn(Optional.of(review));
        when(reviewRepository.findByAgentId(12)).thenReturn(List.of(review));
        when(reviewRepository.findAll()).thenReturn(List.of(review));

        assertEquals(90, reviewService.getByReviewId(90).getReviewId());
        assertEquals(1, reviewService.getByRestaurant(41).size());
        assertEquals(1, reviewService.getByCustomer(7).size());
        assertEquals(55, reviewService.getByOrder(55).getOrderId());
        assertEquals(1, reviewService.getByAgent(12).size());
        assertEquals(1, reviewService.getAllReviews().size());
    }

    @Test
    void deleteReviewDeletesFoundReviewAndMissingOrderThrows() {
        Review review = review();
        when(reviewRepository.findById(90)).thenReturn(Optional.of(review));
        when(reviewRepository.avgFoodRatingByRestaurantId(41)).thenReturn(4.0);
        when(reviewRepository.avgDeliveryRatingByAgentId(12)).thenReturn(4.5);

        reviewService.deleteReview(90);

        verify(reviewRepository).delete(review);
        verify(restaurantClient).updateRating(41, 4.0);
        verify(deliveryClient).updateAgentRating(12, 4.5);

        when(reviewRepository.findByOrderId(404)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> reviewService.getByOrder(404));
    }

    @Test
    void getAvgFoodRatingRoundsAndReturnsCount() {
        when(reviewRepository.avgFoodRatingByRestaurantId(41)).thenReturn(4.26);
        when(reviewRepository.countByRestaurantId(41)).thenReturn(13L);

        AverageRatingResponse response = reviewService.getAvgFoodRating(41);

        assertEquals(4.3, response.getAverageRating());
        assertEquals(13L, response.getTotalReviews());
    }

    @Test
    void getAvgDeliveryRatingRoundsAndReturnsCount() {
        when(reviewRepository.findByAgentIdIsNullAndDeliveryRatingIsNotNull()).thenReturn(List.of());
        when(reviewRepository.avgDeliveryRatingByAgentId(12)).thenReturn(4.74);
        when(reviewRepository.countDeliveryRatingsByAgentId(12)).thenReturn(9L);

        AverageRatingResponse response = reviewService.getAvgDeliveryRating(12);

        assertEquals(4.7, response.getAverageRating());
        assertEquals(9L, response.getTotalReviews());
    }

    @Test
    void getAvgDeliveryRatingBackfillsMissingAgentIdFromOrder() {
        Review missingAgent = review();
        missingAgent.setAgentId(null);

        when(reviewRepository.findByAgentIdIsNullAndDeliveryRatingIsNotNull()).thenReturn(List.of(missingAgent));
        when(orderClient.getById(55)).thenReturn(Map.of("deliveryAgentId", 12));
        when(reviewRepository.save(missingAgent)).thenReturn(missingAgent);
        when(reviewRepository.avgDeliveryRatingByAgentId(12)).thenReturn(5.0);
        when(reviewRepository.countDeliveryRatingsByAgentId(12)).thenReturn(1L);

        AverageRatingResponse response = reviewService.getAvgDeliveryRating(12);

        assertEquals(12, missingAgent.getAgentId());
        assertEquals(5.0, response.getAverageRating());
        assertEquals(1L, response.getTotalReviews());
        verify(deliveryClient).updateAgentRating(12, 5.0);
    }

    @Test
    void verifyReviewMarksReviewAsVerified() {
        Review existing = review();
        when(reviewRepository.findById(90)).thenReturn(Optional.of(existing));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response = reviewService.verifyReview(90);

        assertEquals(true, response.getIsVerified());
    }

    @Test
    void addReviewSwallowsRestaurantSyncFailure() {
        ReviewRequest request = request();

        when(reviewRepository.existsByOrderId(55)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenReturn(review());
        when(reviewRepository.avgFoodRatingByRestaurantId(41)).thenReturn(4.2);
        org.mockito.Mockito.doThrow(new RuntimeException("down"))
            .when(restaurantClient).updateRating(41, 4.2);

        assertDoesNotThrow(() -> reviewService.addReview(7, request));
    }

    private ReviewRequest request() {
        ReviewRequest request = new ReviewRequest();
        request.setOrderId(55);
        request.setRestaurantId(41);
        request.setAgentId(12);
        request.setFoodRating(4);
        request.setDeliveryRating(5);
        request.setComment("Great");
        return request;
    }

    private Review review() {
        return Review.builder()
            .reviewId(90)
            .orderId(55)
            .customerId(7)
            .restaurantId(41)
            .agentId(12)
            .foodRating(4)
            .deliveryRating(5)
            .comment("Great")
            .isVerified(false)
            .build();
    }
}
