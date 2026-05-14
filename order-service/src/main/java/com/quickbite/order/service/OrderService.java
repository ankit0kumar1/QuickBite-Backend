// service/OrderService.java
package com.quickbite.order.service;

import com.quickbite.order.dto.*;
import com.quickbite.order.entity.Order.OrderStatus;
import java.util.List;

public interface OrderService {

    OrderResponse placeOrder(
            Integer customerId,
            PlaceOrderRequest request);

    OrderResponse getOrderById(Integer orderId);

    List<OrderResponse> getAllOrders();

    List<OrderResponse> getOrdersByCustomer(
            Integer customerId);

    List<OrderResponse> getOrdersByRestaurant(
            Integer restaurantId);

    List<OrderResponse> getActiveOrders(
            Integer customerId);

    List<OrderResponse> getAvailableForDelivery();

    OrderResponse assignDeliveryAgent(
            Integer orderId, Integer agentId);

    OrderResponse updateStatus(
            Integer orderId, OrderStatus status);

    OrderResponse cancelOrder(Integer orderId);

    OrderResponse reorderFromHistory(
            Integer orderId, Integer customerId);

    long getOrderCount(Integer restaurantId);
}
