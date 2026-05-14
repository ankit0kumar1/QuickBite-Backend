// controller/CartController.java
package com.quickbite.cart.controller;

import com.quickbite.cart.dto.*;
import com.quickbite.cart.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.getCart(customerId));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(
            @Valid @RequestBody AddItemRequest addRequest,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.addItem(customerId, addRequest));
    }

    @PutMapping("/items")
    public ResponseEntity<CartResponse> updateQuantity(
            @Valid @RequestBody UpdateQuantityRequest req,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.updateQuantity(customerId, req));
    }

    @DeleteMapping("/items/{menuItemId}")
    public ResponseEntity<CartResponse> removeItem(
            @PathVariable Integer menuItemId,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.removeItem(customerId, menuItemId));
    }

    @PostMapping("/promo")
    public ResponseEntity<CartResponse> applyPromo(
            @RequestParam String code,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.applyPromoCode(customerId, code));
    }

    @DeleteMapping
    public ResponseEntity<CartResponse> clearCart(
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.clearCart(customerId));
    }

    @PostMapping("/switch")
    public ResponseEntity<CartResponse> switchRestaurant(
            @Valid @RequestBody AddItemRequest addRequest,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            cartService.switchRestaurant(
                customerId, addRequest));
    }
}