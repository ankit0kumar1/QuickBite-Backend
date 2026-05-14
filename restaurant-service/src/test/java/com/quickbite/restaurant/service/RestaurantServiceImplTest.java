package com.quickbite.restaurant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.restaurant.client.NotificationServiceClient;
import com.quickbite.restaurant.dto.NotificationRequest;
import com.quickbite.restaurant.dto.RestaurantRequest;
import com.quickbite.restaurant.dto.RestaurantResponse;
import com.quickbite.restaurant.entity.Restaurant;
import com.quickbite.restaurant.repository.RestaurantRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RestaurantServiceImplTest {

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private NotificationServiceClient notificationClient;

    @InjectMocks
    private RestaurantServiceImpl restaurantService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(restaurantService, "adminUserId", 15);
    }

    @Test
    void registerCreatesPendingApprovedRestaurantAndNotifiesAdmin() {
        RestaurantRequest request = restaurantRequest();
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> {
            Restaurant restaurant = invocation.getArgument(0);
            restaurant.setRestaurantId(81);
            return restaurant;
        });

        RestaurantResponse response = restaurantService.register(request, 22);

        assertEquals(81, response.getRestaurantId());
        assertEquals(false, response.getIsApproved());
        assertEquals(true, response.getIsOpen());

        ArgumentCaptor<NotificationRequest> captor =
            ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationClient).send(captor.capture(), eq("ADMIN"));
        assertThat(captor.getValue().getMessage()).contains("Spice Hub");
    }

    @Test
    void approveMarksRestaurantApproved() {
        Restaurant restaurant = restaurant(81);
        restaurant.setIsApproved(false);

        when(restaurantRepository.findById(81)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantResponse response = restaurantService.approve(81);

        assertEquals(true, response.getIsApproved());
    }

    @Test
    void toggleOpenFlipsOpenState() {
        Restaurant restaurant = restaurant(81);
        restaurant.setIsOpen(true);

        when(restaurantRepository.findById(81)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantResponse response = restaurantService.toggleOpen(81);

        assertEquals(false, response.getIsOpen());
    }

    @Test
    void updateCopiesEditableFields() {
        Restaurant restaurant = restaurant(81);
        RestaurantRequest request = restaurantRequest();
        request.setName("Updated Name");
        request.setCity("Indore");
        request.setDeliveryRadius(7.0);

        when(restaurantRepository.findById(81)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantResponse response = restaurantService.update(81, request);

        assertEquals("Updated Name", response.getName());
        assertEquals("Indore", response.getCity());
        assertEquals(7.0, response.getDeliveryRadius());
    }

    @Test
    void getAllApprovedMapsRepositoryResults() {
        when(restaurantRepository.findByIsApproved(true)).thenReturn(List.of(restaurant(1), restaurant(2)));

        List<RestaurantResponse> result = restaurantService.getAllApproved();

        assertEquals(2, result.size());
    }

    @Test
    void queryMethodsMapRepositoryResults() {
        Restaurant restaurant = restaurant(81);
        when(restaurantRepository.findById(81)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.findByOwnerId(22)).thenReturn(List.of(restaurant));
        when(restaurantRepository.findByCityIgnoreCase("Bhopal")).thenReturn(List.of(restaurant));
        when(restaurantRepository.findByCuisineIgnoreCase("Indian")).thenReturn(List.of(restaurant));
        when(restaurantRepository.findByNameContainingIgnoreCase("spice")).thenReturn(List.of(restaurant));
        when(restaurantRepository.findNearbyRestaurants(23.25, 77.41, 5.0)).thenReturn(List.of(restaurant));
        when(restaurantRepository.findByIsApproved(false)).thenReturn(List.of(restaurant));

        assertEquals(81, restaurantService.getById(81).getRestaurantId());
        assertEquals(1, restaurantService.getByOwner(22).size());
        assertEquals(1, restaurantService.getByCity("Bhopal").size());
        assertEquals(1, restaurantService.getByCuisine("Indian").size());
        assertEquals(1, restaurantService.searchByName("spice").size());
        assertEquals(1, restaurantService.getNearby(23.25, 77.41, 5.0).size());
        assertEquals(1, restaurantService.getPendingApproval().size());
    }

    @Test
    void deleteRemovesFoundRestaurantAndMissingIdThrows() {
        Restaurant restaurant = restaurant(81);
        when(restaurantRepository.findById(81)).thenReturn(Optional.of(restaurant));

        restaurantService.delete(81);

        verify(restaurantRepository).delete(restaurant);

        when(restaurantRepository.findById(404)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> restaurantService.getById(404));
    }

    @Test
    void updateRatingPersistsNewAverage() {
        Restaurant restaurant = restaurant(81);

        when(restaurantRepository.findById(81)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantResponse response = restaurantService.updateRating(81, 4.8);

        assertEquals(4.8, response.getAvgRating());
    }

    @Test
    void registerDoesNotFailIfNotificationClientThrows() {
        RestaurantRequest request = restaurantRequest();

        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> {
            Restaurant restaurant = invocation.getArgument(0);
            restaurant.setRestaurantId(81);
            return restaurant;
        });
        org.mockito.Mockito.doThrow(new RuntimeException("notification down"))
            .when(notificationClient).send(any(NotificationRequest.class), eq("ADMIN"));

        assertDoesNotThrow(() -> restaurantService.register(request, 22));
    }

    private Restaurant restaurant(Integer id) {
        return Restaurant.builder()
            .restaurantId(id)
            .ownerId(22)
            .name("Spice Hub")
            .description("North Indian")
            .cuisine("Indian")
            .address("Church Road")
            .city("Bhopal")
            .latitude(23.25)
            .longitude(77.41)
            .phone("9999999999")
            .deliveryRadius(5.0)
            .minOrderAmount(100.0)
            .estimatedDeliveryMin(30)
            .avgRating(4.2)
            .isOpen(true)
            .isApproved(true)
            .build();
    }

    private RestaurantRequest restaurantRequest() {
        RestaurantRequest request = new RestaurantRequest();
        request.setName("Spice Hub");
        request.setDescription("North Indian");
        request.setCuisine("Indian");
        request.setAddress("Church Road");
        request.setCity("Bhopal");
        request.setLatitude(23.25);
        request.setLongitude(77.41);
        request.setPhone("9999999999");
        request.setDeliveryRadius(5.0);
        request.setMinOrderAmount(100.0);
        request.setEstimatedDeliveryMin(30);
        request.setOpeningHours("10AM - 11PM");
        return request;
    }
}
