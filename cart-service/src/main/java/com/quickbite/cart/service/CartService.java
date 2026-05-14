// service/CartService.java
package com.quickbite.cart.service;

import com.quickbite.cart.dto.*;

public interface CartService {

    CartResponse getCart(Integer customerId);

    CartResponse addItem(
            Integer customerId,
            AddItemRequest request);

    CartResponse updateQuantity(
            Integer customerId,
            UpdateQuantityRequest request);

    CartResponse removeItem(
            Integer customerId,
            Integer menuItemId);

    CartResponse applyPromoCode(
            Integer customerId,
            String promoCode);

    CartResponse clearCart(Integer customerId);

    CartResponse switchRestaurant(
            Integer customerId,
            AddItemRequest request);
}