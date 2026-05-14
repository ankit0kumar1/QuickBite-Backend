// order-service/client/PaymentServiceClient.java
package com.quickbite.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "payment-service")
public interface PaymentServiceClient {

    // Process refund when order cancelled
    @PostMapping("/api/v1/payments/refund/{orderId}")
    Object refund(@PathVariable Integer orderId);
}