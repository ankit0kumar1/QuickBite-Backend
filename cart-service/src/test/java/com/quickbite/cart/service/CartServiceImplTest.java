package com.quickbite.cart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.cart.dto.AddItemRequest;
import com.quickbite.cart.dto.CartResponse;
import com.quickbite.cart.dto.UpdateQuantityRequest;
import com.quickbite.cart.entity.Cart;
import com.quickbite.cart.entity.CartItem;
import com.quickbite.cart.repository.CartItemRepository;
import com.quickbite.cart.repository.CartRepository;
import java.util.ArrayList;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @InjectMocks
    private CartServiceImpl cartService;

    @Test
    void addItemAddsNewItemAndCalculatesTotal() {
        Cart cart = emptyCart(3);
        AddItemRequest request = addRequest(10, 101, "Burger", 120.0, 2);

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.addItem(3, request);

        assertEquals(10, response.getRestaurantId());
        assertEquals(240.0, response.getTotalPrice());
        assertEquals(240.0, response.getFinalPrice());
        assertEquals(1, response.getItems().size());
        assertEquals(2, response.getTotalItems());
    }

    @Test
    void addItemMergesExistingMenuItemQuantity() {
        Cart cart = emptyCart(3);
        cart.setRestaurantId(10);
        cart.getItems().add(CartItem.builder()
            .menuItemId(101)
            .name("Burger")
            .price(120.0)
            .quantity(1)
            .cart(cart)
            .build());

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.addItem(3, addRequest(10, 101, "Burger", 120.0, 2));

        assertEquals(1, response.getItems().size());
        assertEquals(3, response.getItems().get(0).getQuantity());
        assertEquals(360.0, response.getTotalPrice());
    }

    @Test
    void addItemRejectsDifferentRestaurantWhenCartNotEmpty() {
        Cart cart = emptyCart(3);
        cart.setRestaurantId(10);
        cart.getItems().add(CartItem.builder()
            .menuItemId(101)
            .name("Burger")
            .price(120.0)
            .quantity(1)
            .cart(cart)
            .build());

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> cartService.addItem(3, addRequest(20, 201, "Pizza", 200.0, 1)));

        assertThat(error.getMessage()).contains("DIFFERENT_RESTAURANT");
    }

    @Test
    void updateQuantityToZeroClearsRestaurantAndPromoWhenCartBecomesEmpty() {
        Cart cart = emptyCart(3);
        cart.setRestaurantId(10);
        cart.setPromoCode("SAVE20");
        cart.setDiscountAmount(20.0);
        cart.setTotalPrice(100.0);
        cart.setFinalPrice(80.0);
        cart.getItems().add(CartItem.builder()
            .menuItemId(101)
            .name("Burger")
            .price(100.0)
            .quantity(1)
            .cart(cart)
            .build());

        UpdateQuantityRequest request = new UpdateQuantityRequest();
        request.setMenuItemId(101);
        request.setQuantity(0);

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.updateQuantity(3, request);

        assertEquals(0, response.getItems().size());
        assertEquals(null, response.getRestaurantId());
        assertEquals(null, response.getPromoCode());
        assertEquals(0.0, response.getDiscountAmount());
        assertEquals(0.0, response.getFinalPrice());
    }

    @Test
    void getCartCreatesCartWhenMissing() {
        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.getCart(3);

        assertEquals(3, response.getCustomerId());
        assertEquals(0.0, response.getFinalPrice());
    }

    @Test
    void updateQuantityChangesExistingItemQuantity() {
        Cart cart = emptyCart(3);
        cart.setRestaurantId(10);
        cart.getItems().add(CartItem.builder().menuItemId(101).name("Burger").price(100.0).quantity(1).cart(cart).build());
        UpdateQuantityRequest request = new UpdateQuantityRequest();
        request.setMenuItemId(101);
        request.setQuantity(3);

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.updateQuantity(3, request);

        assertEquals(3, response.getItems().get(0).getQuantity());
        assertEquals(300.0, response.getTotalPrice());
    }

    @Test
    void removeItemDeletesItemAndKeepsRestaurantWhenItemsRemain() {
        Cart cart = emptyCart(3);
        cart.setRestaurantId(10);
        CartItem first = CartItem.builder().menuItemId(101).name("Burger").price(100.0).quantity(1).cart(cart).build();
        CartItem second = CartItem.builder().menuItemId(102).name("Fries").price(50.0).quantity(1).cart(cart).build();
        cart.getItems().add(first);
        cart.getItems().add(second);

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.removeItem(3, 101);

        assertEquals(1, response.getItems().size());
        assertEquals(10, response.getRestaurantId());
        assertEquals(102, response.getItems().get(0).getMenuItemId());
    }

    @Test
    void missingCartItemOperationsThrow() {
        Cart cart = emptyCart(3);
        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));

        UpdateQuantityRequest request = new UpdateQuantityRequest();
        request.setMenuItemId(999);
        request.setQuantity(1);

        assertThrows(RuntimeException.class, () -> cartService.updateQuantity(3, request));
        assertThrows(RuntimeException.class, () -> cartService.removeItem(3, 999));
    }

    @Test
    void applyPromoCodeCapsDiscountAtTotalPrice() {
        Cart cart = emptyCart(3);
        cart.setTotalPrice(40.0);
        cart.setFinalPrice(40.0);

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.applyPromoCode(3, "FLAT50");

        assertEquals("FLAT50", response.getPromoCode());
        assertEquals(40.0, response.getDiscountAmount());
        assertEquals(0.0, response.getFinalPrice());
    }

    @Test
    void switchRestaurantClearsOldItemsAndAddsNewItem() {
        Cart existing = emptyCart(3);
        existing.setRestaurantId(10);
        existing.setPromoCode("WELCOME10");
        existing.setDiscountAmount(12.0);
        existing.setFinalPrice(108.0);
        existing.getItems().add(CartItem.builder()
            .menuItemId(101)
            .name("Burger")
            .price(120.0)
            .quantity(1)
            .cart(existing)
            .build());

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(existing));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.switchRestaurant(3, addRequest(20, 201, "Pizza", 250.0, 1));

        assertEquals(20, response.getRestaurantId());
        assertEquals(1, response.getItems().size());
        assertEquals(201, response.getItems().get(0).getMenuItemId());
        assertEquals(250.0, response.getFinalPrice());
    }

    @Test
    void clearCartResetsAllTotalsAndRestaurant() {
        Cart cart = emptyCart(3);
        cart.setRestaurantId(10);
        cart.setPromoCode("SAVE20");
        cart.setDiscountAmount(40.0);
        cart.setTotalPrice(200.0);
        cart.setFinalPrice(160.0);
        cart.getItems().add(CartItem.builder().menuItemId(101).name("Burger").price(100.0).quantity(2).cart(cart).build());

        when(cartRepository.findByCustomerId(3)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartResponse response = cartService.clearCart(3);

        assertEquals(0, response.getItems().size());
        assertEquals(0.0, response.getTotalPrice());
        assertEquals(0.0, response.getFinalPrice());
        assertEquals(null, response.getRestaurantId());
    }

    private Cart emptyCart(Integer customerId) {
        return Cart.builder()
            .customerId(customerId)
            .items(new ArrayList<>())
            .totalPrice(0.0)
            .discountAmount(0.0)
            .finalPrice(0.0)
            .build();
    }

    private AddItemRequest addRequest(Integer restaurantId, Integer menuItemId,
            String name, Double price, Integer quantity) {
        AddItemRequest request = new AddItemRequest();
        request.setRestaurantId(restaurantId);
        request.setMenuItemId(menuItemId);
        request.setName(name);
        request.setPrice(price);
        request.setQuantity(quantity);
        return request;
    }
}
