// controller/OrderController.java
package com.quickbite.order.controller;

import com.quickbite.order.dto.*;
import com.quickbite.order.entity.Order.OrderStatus;
import com.quickbite.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(
            @Valid @RequestBody PlaceOrderRequest request,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            orderService.placeOrder(customerId, request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getById(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            orderService.getOrderById(id));
    }

    @GetMapping("/admin/all")
    public ResponseEntity<List<OrderResponse>> getAllOrders(
            @RequestHeader("X-User-Role") String role) {
        if (!"ADMIN".equals(role)) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @GetMapping("/my")
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            orderService.getOrdersByCustomer(customerId));
    }

    @GetMapping("/my/active")
    public ResponseEntity<List<OrderResponse>> getActiveOrders(
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            orderService.getActiveOrders(customerId));
    }

    @GetMapping("/delivery/available")
    public ResponseEntity<List<OrderResponse>>
            getAvailableForDelivery() {
        return ResponseEntity.ok(
            orderService.getAvailableForDelivery());
    }

    @PutMapping("/{id}/delivery-agent/{agentId}")
    public ResponseEntity<OrderResponse> assignDeliveryAgent(
            @PathVariable Integer id,
            @PathVariable Integer agentId) {
        return ResponseEntity.ok(
            orderService.assignDeliveryAgent(id, agentId));
    }

    @GetMapping("/restaurant/{restaurantId}")
    public ResponseEntity<List<OrderResponse>> getByRestaurant(
            @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            orderService.getOrdersByRestaurant(restaurantId));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable Integer id,
            @RequestParam OrderStatus status) {
        return ResponseEntity.ok(
            orderService.updateStatus(id, status));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            orderService.cancelOrder(id));
    }

    @PostMapping("/{id}/reorder")
    public ResponseEntity<OrderResponse> reorder(
            @PathVariable Integer id,
            @RequestHeader("X-User-Id") Integer customerId) {
        return ResponseEntity.ok(
            orderService.reorderFromHistory(id, customerId));
    }

    @GetMapping("/count/{restaurantId}")
    public ResponseEntity<Long> getCount(
            @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            orderService.getOrderCount(restaurantId));
    }
}
