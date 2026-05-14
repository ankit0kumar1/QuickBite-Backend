// order-service/client/CartServiceClient.java
package com.quickbite.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "cart-service")
public interface CartServiceClient {

    // Get cart for a customer
    @GetMapping("/api/v1/cart")
    Object getCart(
        @RequestHeader("X-User-Id") Integer customerId
    );

    // Clear cart after order placed
    @DeleteMapping("/api/v1/cart")
    void clearCart(
        @RequestHeader("X-User-Id") Integer customerId
    );
}