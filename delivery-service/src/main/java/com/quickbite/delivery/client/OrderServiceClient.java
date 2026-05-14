// client/OrderServiceClient.java
package com.quickbite.delivery.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@FeignClient(
    name = "order-service",
    url = "${clients.order-service.url:http://localhost:8085}")
public interface OrderServiceClient {

    @GetMapping("/api/v1/orders/delivery/available")
    List<Map<String, Object>> getAvailableForDelivery();

    @GetMapping("/api/v1/orders/{id}")
    Map<String, Object> getById(@PathVariable Integer id);

    @PutMapping("/api/v1/orders/{id}/delivery-agent/{agentId}")
    Map<String, Object> assignDeliveryAgent(
        @PathVariable Integer id,
        @PathVariable Integer agentId);

    // Update order status when delivery progresses
    @PutMapping("/api/v1/orders/{id}/status")
    Map<String, Object> updateStatus(
        @PathVariable Integer id,
        @RequestParam String status);
}
