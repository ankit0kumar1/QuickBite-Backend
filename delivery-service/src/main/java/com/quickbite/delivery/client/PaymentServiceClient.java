// client/PaymentServiceClient.java
package com.quickbite.delivery.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@FeignClient(name = "payment-service")
public interface PaymentServiceClient {

    // Confirm COD payment when order is delivered
    @PutMapping("/api/v1/payments/cod/{paymentId}/confirm")
    Map<String, Object> confirmCod(
        @PathVariable Integer paymentId);

    // Get payment by orderId to find paymentId
    @GetMapping("/api/v1/payments/order/{orderId}")
    Map<String, Object> getByOrder(
        @PathVariable Integer orderId);
}