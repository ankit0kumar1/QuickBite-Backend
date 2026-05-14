package com.quickbite.cart.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.cart.dto.AddItemRequest;
import com.quickbite.cart.dto.CartResponse;
import com.quickbite.cart.dto.UpdateQuantityRequest;
import com.quickbite.cart.service.CartService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class CartControllerTest {

    @Mock
    private CartService cartService;

    @InjectMocks
    private CartController controller;

    @Test
    void addItemUsesCustomerHeader() {
        AddItemRequest request = new AddItemRequest();
        request.setRestaurantId(10);
        CartResponse response = CartResponse.builder().customerId(40).restaurantId(10).build();
        when(cartService.addItem(40, request)).thenReturn(response);

        ResponseEntity<CartResponse> entity = controller.addItem(request, 40);

        assertEquals(10, entity.getBody().getRestaurantId());
        verify(cartService).addItem(40, request);
    }

    @Test
    void applyPromoDelegatesCode() {
        CartResponse response = CartResponse.builder().promoCode("SAVE20").discountAmount(20.0).build();
        when(cartService.applyPromoCode(40, "SAVE20")).thenReturn(response);

        ResponseEntity<CartResponse> entity = controller.applyPromo("SAVE20", 40);

        assertEquals("SAVE20", entity.getBody().getPromoCode());
    }

    @Test
    void updateQuantityDelegatesBody() {
        UpdateQuantityRequest request = new UpdateQuantityRequest();
        request.setMenuItemId(101);
        request.setQuantity(2);
        CartResponse response = CartResponse.builder().totalItems(2).build();
        when(cartService.updateQuantity(40, request)).thenReturn(response);

        ResponseEntity<CartResponse> entity = controller.updateQuantity(request, 40);

        assertEquals(2, entity.getBody().getTotalItems());
    }

    @Test
    void remainingEndpointsDelegateWithCustomerHeader() {
        AddItemRequest addRequest = new AddItemRequest();
        CartResponse response = CartResponse.builder().customerId(40).restaurantId(10).build();

        when(cartService.getCart(40)).thenReturn(response);
        when(cartService.removeItem(40, 101)).thenReturn(response);
        when(cartService.clearCart(40)).thenReturn(response);
        when(cartService.switchRestaurant(40, addRequest)).thenReturn(response);

        assertEquals(response, controller.getCart(40).getBody());
        assertEquals(response, controller.removeItem(101, 40).getBody());
        assertEquals(response, controller.clearCart(40).getBody());
        assertEquals(response, controller.switchRestaurant(addRequest, 40).getBody());
    }
}
