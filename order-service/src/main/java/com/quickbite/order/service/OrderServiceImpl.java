package com.quickbite.order.service;

import com.quickbite.order.client.RestaurantServiceClient;
import com.quickbite.order.dto.*;
import com.quickbite.order.entity.Order;
import com.quickbite.order.entity.Order.OrderStatus;
import com.quickbite.order.entity.OrderItem;
import com.quickbite.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j                          // ← NEW
public class OrderServiceImpl implements OrderService {

    private static final double GST_RATE = 0.05;
    private static final double PLATFORM_FEE = 5.0;
    private static final double DELIVERY_CHARGE = 20.0;

    private final OrderRepository orderRepository;
    private final RestaurantServiceClient restaurantClient;

    // ── NEW: RabbitMQ ──────────────────────────────────
    private final RabbitTemplate rabbitTemplate;

    @Value("${rabbitmq.exchange}")
    private String exchange;

    @Value("${rabbitmq.routing-key}")
    private String routingKey;
    // ───────────────────────────────────────────────────

    @Override
    public OrderResponse placeOrder(
            Integer customerId,
            PlaceOrderRequest request) {

        double totalAmount = request.getTotalAmount() == null ? 0.0 : request.getTotalAmount();
        double discountAmount = request.getDiscountAmount() == null ? 0.0 : request.getDiscountAmount();
        double finalAmount = calculateFinalAmount(totalAmount, discountAmount);

        Order order = Order.builder()
                .customerId(customerId)
                .restaurantId(request.getRestaurantId())
                .totalAmount(totalAmount)
                .discountAmount(discountAmount)
                .finalAmount(finalAmount)
                .modeOfPayment(request.getModeOfPayment())
                .orderStatus(OrderStatus.PLACED)
                .deliveryAddress(request.getDeliveryAddress())
                .deliveryLatitude(request.getDeliveryLatitude())
                .deliveryLongitude(request.getDeliveryLongitude())
                .specialInstructions(
                    request.getSpecialInstructions())
                .promoCode(request.getPromoCode())
                .build();

        List<OrderItem> items = request.getItems()
            .stream()
            .map(i -> OrderItem.builder()
                    .order(order)
                    .menuItemId(i.getMenuItemId())
                    .name(i.getName())
                    .price(i.getPrice())
                    .quantity(i.getQuantity())
                    .customization(i.getCustomization())
                    .build())
            .collect(Collectors.toList());

        order.setOrderItems(items);
        Order saved = orderRepository.save(order);

        // ── NEW: Publish PLACED event ──────────────────
        publishOrderEvent(saved, "PLACED");
        // ───────────────────────────────────────────────

        return toResponse(saved);
    }

    @Override
    public OrderResponse getOrderById(Integer orderId) {
        return toResponse(findById(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByOrderDateDesc()
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<OrderResponse> getOrdersByCustomer(
            Integer customerId) {
        return orderRepository
            .findByCustomerIdOrderByOrderDateDesc(customerId)
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<OrderResponse> getOrdersByRestaurant(
            Integer restaurantId) {
        return orderRepository
            .findByRestaurantIdOrderByOrderDateDesc(
                restaurantId)
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<OrderResponse> getActiveOrders(
            Integer customerId) {
        return orderRepository
            .findByCustomerIdOrderByOrderDateDesc(customerId)
            .stream()
            .filter(o ->
                o.getOrderStatus() != OrderStatus.DELIVERED &&
                o.getOrderStatus() != OrderStatus.CANCELLED)
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getAvailableForDelivery() {
        return orderRepository
            .findByOrderStatusAndDeliveryAgentIdIsNull(
                OrderStatus.PREPARING)
            .stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Override
    public OrderResponse assignDeliveryAgent(
            Integer orderId, Integer agentId) {

        Order order = findById(orderId);
        if (order.getOrderStatus() != OrderStatus.PREPARING) {
            throw new RuntimeException(
                "Order is not ready for delivery: "
                + order.getOrderStatus());
        }
        if (order.getDeliveryAgentId() != null) {
            throw new RuntimeException(
                "Order already has a delivery agent assigned");
        }

        order.setDeliveryAgentId(agentId);
        Order saved = orderRepository.save(order);
        publishOrderEvent(saved, saved.getOrderStatus().name());
        return toResponse(saved);
    }

    private double calculateFinalAmount(double totalAmount, double discountAmount) {
        double taxableAmount = Math.max(totalAmount - discountAmount, 0.0);
        if (taxableAmount <= 0.0) {
            return 0.0;
        }
        double gstAmount = taxableAmount * GST_RATE;
        return Math.round((taxableAmount + gstAmount + PLATFORM_FEE + DELIVERY_CHARGE) * 100.0) / 100.0;
    }

    @Override
    public OrderResponse updateStatus(
            Integer orderId, OrderStatus status) {

        Order order = findById(orderId);
        validateStatusTransition(
            order.getOrderStatus(), status);
        order.setOrderStatus(status);
        Order saved = orderRepository.save(order);

        // ── NEW: Publish status update event ───────────
        publishOrderEvent(saved, status.name());
        // ───────────────────────────────────────────────

        return toResponse(saved);
    }

    @Override
    public OrderResponse cancelOrder(Integer orderId) {

        Order order = findById(orderId);

        if (order.getOrderStatus() != OrderStatus.PLACED &&
            order.getOrderStatus() != OrderStatus.CONFIRMED) {
            throw new RuntimeException(
                "Order cannot be cancelled at this stage: "
                + order.getOrderStatus());
        }

        order.setOrderStatus(OrderStatus.CANCELLED);
        Order saved = orderRepository.save(order);

        // ── NEW: Publish CANCELLED event ───────────────
        publishOrderEvent(saved, "CANCELLED");
        // ───────────────────────────────────────────────

        return toResponse(saved);
    }

    @Override
    public OrderResponse reorderFromHistory(
            Integer orderId, Integer customerId) {

        Order original = findById(orderId);

        if (!original.getCustomerId().equals(customerId)) {
            throw new RuntimeException(
                "Unauthorized: Order does not belong to you");
        }

        Order newOrder = Order.builder()
                .customerId(customerId)
                .restaurantId(original.getRestaurantId())
                .totalAmount(original.getTotalAmount())
                .discountAmount(0.0)
                .finalAmount(original.getTotalAmount())
                .modeOfPayment(original.getModeOfPayment())
                .orderStatus(OrderStatus.PLACED)
                .deliveryAddress(original.getDeliveryAddress())
                .deliveryLatitude(original.getDeliveryLatitude())
                .deliveryLongitude(original.getDeliveryLongitude())
                .specialInstructions(
                    original.getSpecialInstructions())
                .build();

        List<OrderItem> newItems = original.getOrderItems()
            .stream()
            .map(i -> OrderItem.builder()
                    .order(newOrder)
                    .menuItemId(i.getMenuItemId())
                    .name(i.getName())
                    .price(i.getPrice())
                    .quantity(i.getQuantity())
                    .customization(i.getCustomization())
                    .build())
            .collect(Collectors.toList());

        newOrder.setOrderItems(newItems);
        Order saved = orderRepository.save(newOrder);

        // ── NEW: Publish PLACED event for reorder ──────
        publishOrderEvent(saved, "PLACED");
        // ───────────────────────────────────────────────

        return toResponse(saved);
    }

    @Override
    public long getOrderCount(Integer restaurantId) {
        return orderRepository
            .countByRestaurantId(restaurantId);
    }

    // ─── Helpers ──────────────────────────────────────

    // ── NEW: Publish OrderEvent to RabbitMQ ───────────
    private void publishOrderEvent(
            Order order, String status) {
        try {
            OrderEvent event = OrderEvent.builder()
                    .orderId(order.getOrderId())
                    .customerId(order.getCustomerId())
                    .restaurantId(order.getRestaurantId())
                    .ownerId(resolveOwnerId(order.getRestaurantId()))
                    .deliveryAgentId(
                        order.getDeliveryAgentId())
                    .orderStatus(status)
                    .finalAmount(order.getFinalAmount())
                    .modeOfPayment(order.getModeOfPayment())
                    .build();

            rabbitTemplate.convertAndSend(
                    exchange, routingKey, event);

            log.info("OrderEvent published → " +
                    "orderId={} | status={}",
                    order.getOrderId(), status);

        } catch (Exception e) {
            // Don't fail the order if RabbitMQ is down
            log.error("Failed to publish OrderEvent " +
                    "for orderId={} | error={}",
                    order.getOrderId(), e.getMessage());
        }
    }

    private Integer resolveOwnerId(Integer restaurantId) {
        try {
            RestaurantResponse restaurant =
                    restaurantClient.getById(restaurantId);
            return restaurant != null ? restaurant.getOwnerId() : null;
        } catch (Exception e) {
            log.error("Failed to resolve owner for restaurantId={}: {}",
                    restaurantId, e.getMessage());
            return null;
        }
    }
    // ───────────────────────────────────────────────────

    private Order findById(Integer orderId) {
        return orderRepository.findById(orderId)
            .orElseThrow(() -> new RuntimeException(
                "Order not found: " + orderId));
    }

    private void validateStatusTransition(
            OrderStatus current, OrderStatus next) {

        boolean valid = switch (current) {
            case PLACED    ->
                next == OrderStatus.CONFIRMED ||
                next == OrderStatus.CANCELLED;
            case CONFIRMED ->
                next == OrderStatus.PREPARING ||
                next == OrderStatus.CANCELLED;
            case PREPARING ->
                next == OrderStatus.PICKED_UP;
            case PICKED_UP ->
                next == OrderStatus.DELIVERED;
            default        -> false;
        };

        if (!valid) {
            throw new RuntimeException(
                "Invalid status transition: "
                + current + " → " + next);
        }
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses =
            order.getOrderItems().stream()
                .map(i -> OrderItemResponse.builder()
                    .orderItemId(i.getOrderItemId())
                    .menuItemId(i.getMenuItemId())
                    .name(i.getName())
                    .price(i.getPrice())
                    .quantity(i.getQuantity())
                    .subtotal(i.getSubtotal())
                    .customization(i.getCustomization())
                    .build())
                .collect(Collectors.toList());

        return OrderResponse.builder()
                .orderId(order.getOrderId())
                .customerId(order.getCustomerId())
                .restaurantId(order.getRestaurantId())
                .deliveryAgentId(order.getDeliveryAgentId())
                .orderItems(itemResponses)
                .totalAmount(order.getTotalAmount())
                .discountAmount(order.getDiscountAmount())
                .finalAmount(order.getFinalAmount())
                .modeOfPayment(order.getModeOfPayment())
                .orderStatus(order.getOrderStatus())
                .orderDate(order.getOrderDate())
                .estimatedDelivery(order.getEstimatedDelivery())
                .deliveryAddress(order.getDeliveryAddress())
                .deliveryLatitude(order.getDeliveryLatitude())
                .deliveryLongitude(order.getDeliveryLongitude())
                .specialInstructions(
                    order.getSpecialInstructions())
                .promoCode(order.getPromoCode())
                .build();
    }
}
