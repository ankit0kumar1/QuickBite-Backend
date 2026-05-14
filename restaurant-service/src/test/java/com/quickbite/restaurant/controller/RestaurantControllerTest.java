package com.quickbite.restaurant.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.restaurant.dto.RestaurantRequest;
import com.quickbite.restaurant.dto.RestaurantResponse;
import com.quickbite.restaurant.service.RestaurantService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class RestaurantControllerTest {

    @Mock
    private RestaurantService restaurantService;

    @InjectMocks
    private RestaurantController controller;

    @Test
    void registerUsesOwnerHeader() {
        RestaurantRequest request = new RestaurantRequest();
        RestaurantResponse response = RestaurantResponse.builder().restaurantId(81).ownerId(22).build();
        when(restaurantService.register(request, 22)).thenReturn(response);

        ResponseEntity<RestaurantResponse> entity = controller.register(request, 22);

        assertEquals(81, entity.getBody().getRestaurantId());
        verify(restaurantService).register(request, 22);
    }

    @Test
    void getAnalyticsBuildsExpectedMap() {
        RestaurantResponse response = RestaurantResponse.builder()
            .restaurantId(81)
            .name("Spice Hub")
            .avgRating(4.5)
            .isOpen(true)
            .estimatedDeliveryMin(30)
            .minOrderAmount(100.0)
            .deliveryRadius(5.0)
            .build();
        when(restaurantService.getById(81)).thenReturn(response);

        ResponseEntity<Map<String, Object>> entity = controller.getAnalytics(81);

        assertEquals("Spice Hub", entity.getBody().get("name"));
        assertEquals(4.5, entity.getBody().get("avgRating"));
    }

    @Test
    void getByCityReturnsServiceList() {
        when(restaurantService.getByCity("Bhopal")).thenReturn(List.of(
            RestaurantResponse.builder().restaurantId(1).build(),
            RestaurantResponse.builder().restaurantId(2).build()
        ));

        ResponseEntity<List<RestaurantResponse>> entity = controller.getByCity("Bhopal");

        assertEquals(2, entity.getBody().size());
    }

    @Test
    void remainingQueryEndpointsDelegateToService() {
        RestaurantResponse response = RestaurantResponse.builder().restaurantId(81).build();
        List<RestaurantResponse> list = List.of(response);

        when(restaurantService.getById(81)).thenReturn(response);
        when(restaurantService.getAllApproved()).thenReturn(list);
        when(restaurantService.getByCuisine("Indian")).thenReturn(list);
        when(restaurantService.searchByName("spice")).thenReturn(list);
        when(restaurantService.getNearby(23.1, 77.2, 5.0)).thenReturn(list);
        when(restaurantService.getByOwner(22)).thenReturn(list);
        when(restaurantService.getPendingApproval()).thenReturn(list);

        assertEquals(response, controller.getById(81).getBody());
        assertEquals(list, controller.getAll().getBody());
        assertEquals(list, controller.getByCuisine("Indian").getBody());
        assertEquals(list, controller.search("spice").getBody());
        assertEquals(list, controller.getNearby(23.1, 77.2, 5.0).getBody());
        assertEquals(list, controller.getMyRestaurants(22).getBody());
        assertEquals(list, controller.getPending().getBody());
    }

    @Test
    void mutationEndpointsDelegateToService() {
        RestaurantRequest request = new RestaurantRequest();
        RestaurantResponse response = RestaurantResponse.builder().restaurantId(81).avgRating(4.2).build();

        when(restaurantService.update(81, request)).thenReturn(response);
        when(restaurantService.toggleOpen(81)).thenReturn(response);
        when(restaurantService.approve(81)).thenReturn(response);
        when(restaurantService.updateRating(81, 4.2)).thenReturn(response);

        assertEquals(response, controller.update(81, request).getBody());
        assertEquals(response, controller.toggleOpen(81).getBody());
        assertEquals(response, controller.approve(81).getBody());
        assertEquals(response, controller.updateRating(81, 4.2).getBody());
        assertEquals("Restaurant deleted", controller.delete(81).getBody());
        verify(restaurantService).delete(81);
    }
}
