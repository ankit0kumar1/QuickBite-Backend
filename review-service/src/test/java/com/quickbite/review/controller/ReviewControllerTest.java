package com.quickbite.review.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.review.dto.AverageRatingResponse;
import com.quickbite.review.dto.ReviewRequest;
import com.quickbite.review.dto.ReviewResponse;
import com.quickbite.review.service.ReviewService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewControllerTest {

    @Mock
    private ReviewService reviewService;

    @InjectMocks
    private ReviewController controller;

    @Test
    void reviewCrudEndpointsDelegateToService() {
        ReviewRequest request = new ReviewRequest();
        ReviewResponse response = ReviewResponse.builder().reviewId(1).customerId(40).restaurantId(10).build();

        when(reviewService.addReview(40, request)).thenReturn(response);
        when(reviewService.getByReviewId(1)).thenReturn(response);
        when(reviewService.updateReview(1, 40, request)).thenReturn(response);

        assertEquals(response, controller.addReview(request, 40).getBody());
        assertEquals(response, controller.getById(1).getBody());
        assertEquals(response, controller.updateReview(1, request, 40).getBody());
        assertEquals("Review deleted", controller.deleteReview(1).getBody());
        verify(reviewService).deleteReview(1);
    }

    @Test
    void reviewQueryEndpointsDelegateToService() {
        ReviewResponse response = ReviewResponse.builder().reviewId(1).customerId(40).restaurantId(10).orderId(99).agentId(7).build();
        List<ReviewResponse> list = List.of(response);

        when(reviewService.getByRestaurant(10)).thenReturn(list);
        when(reviewService.getByCustomer(40)).thenReturn(list);
        when(reviewService.getByOrder(99)).thenReturn(response);
        when(reviewService.getByAgent(7)).thenReturn(list);
        when(reviewService.getAllReviews()).thenReturn(list);

        assertEquals(list, controller.getByRestaurant(10).getBody());
        assertEquals(list, controller.getMyReviews(40).getBody());
        assertEquals(response, controller.getByOrder(99).getBody());
        assertEquals(list, controller.getByAgent(7).getBody());
        assertEquals(list, controller.getAllReviews().getBody());
    }

    @Test
    void ratingAndModerationEndpointsDelegateToService() {
        AverageRatingResponse avg = AverageRatingResponse.builder().entityId(10).averageRating(4.5).totalReviews(2L).build();
        ReviewResponse verified = ReviewResponse.builder().reviewId(1).isVerified(true).build();

        when(reviewService.getAvgFoodRating(10)).thenReturn(avg);
        when(reviewService.getAvgDeliveryRating(7)).thenReturn(avg);
        when(reviewService.verifyReview(1)).thenReturn(verified);

        assertEquals(avg, controller.getAvgFoodRating(10).getBody());
        assertEquals(avg, controller.getAvgDeliveryRating(7).getBody());
        assertEquals(verified, controller.verifyReview(1).getBody());
    }
}
