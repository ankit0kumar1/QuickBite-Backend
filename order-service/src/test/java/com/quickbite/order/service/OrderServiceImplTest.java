package com.quickbite.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.order.client.RestaurantServiceClient;
import com.quickbite.order.dto.CartItemDto;
import com.quickbite.order.dto.OrderEvent;
import com.quickbite.order.dto.OrderResponse;
import com.quickbite.order.dto.PlaceOrderRequest;
import com.quickbite.order.dto.RestaurantResponse;
import com.quickbite.order.entity.Order;
import com.quickbite.order.entity.Order.OrderStatus;
import com.quickbite.order.entity.OrderItem;
import com.quickbite.order.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RestaurantServiceClient restaurantClient;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(orderService, "exchange", "quickbite.exchange");
        ReflectionTestUtils.setField(orderService, "routingKey", "order.notification");
    }

    @Test
    void placeOrderPersistsCoordinatesAndPublishesOrderEvent() {
        PlaceOrderRequest request = placeOrderRequest();
        RestaurantResponse restaurant = new RestaurantResponse();
        restaurant.setRestaurantId(41);
        restaurant.setOwnerId(9);
        restaurant.setName("Spice Hub");

        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setOrderId(1001);
            order.setOrderDate(LocalDateTime.now());
            order.setEstimatedDelivery(LocalDateTime.now().plusMinutes(45));
            return order;
        });
        when(restaurantClient.getById(41)).thenReturn(restaurant);

        OrderResponse response = orderService.placeOrder(17, request);

        assertEquals(1001, response.getOrderId());
        assertEquals(23.2333, response.getDeliveryLatitude());
        assertEquals(77.4333, response.getDeliveryLongitude());
        assertEquals(1, response.getOrderItems().size());

        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("quickbite.exchange"), eq("order.notification"), eventCaptor.capture());
        assertEquals("PLACED", eventCaptor.getValue().getOrderStatus());
        assertEquals(9, eventCaptor.getValue().getOwnerId());
    }

    @Test
    void getAvailableForDeliveryMapsPreparedOrdersWithCoordinates() {
        Order order = baseOrder(51, OrderStatus.PREPARING);
        when(orderRepository.findByOrderStatusAndDeliveryAgentIdIsNull(OrderStatus.PREPARING))
            .thenReturn(List.of(order));

        List<OrderResponse> result = orderService.getAvailableForDelivery();

        assertEquals(1, result.size());
        assertEquals(23.2333, result.get(0).getDeliveryLatitude());
        assertEquals(77.4333, result.get(0).getDeliveryLongitude());
    }

    @Test
    void assignDeliveryAgentUpdatesOrderAndPublishesEvent() {
        Order order = baseOrder(52, OrderStatus.PREPARING);
        RestaurantResponse restaurant = new RestaurantResponse();
        restaurant.setOwnerId(11);

        when(orderRepository.findById(52)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(restaurantClient.getById(41)).thenReturn(restaurant);

        OrderResponse response = orderService.assignDeliveryAgent(52, 77);

        assertEquals(77, response.getDeliveryAgentId());
        verify(rabbitTemplate).convertAndSend(eq("quickbite.exchange"), eq("order.notification"), any(OrderEvent.class));
    }

    @Test
    void updateStatusRejectsInvalidTransition() {
        Order order = baseOrder(53, OrderStatus.PLACED);
        when(orderRepository.findById(53)).thenReturn(Optional.of(order));

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> orderService.updateStatus(53, OrderStatus.DELIVERED));

        assertThat(error.getMessage()).contains("Invalid status transition");
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void updateStatusAllowsValidTransitionAndPublishesEvent() {
        Order order = baseOrder(54, OrderStatus.CONFIRMED);
        RestaurantResponse restaurant = new RestaurantResponse();
        restaurant.setOwnerId(11);

        when(orderRepository.findById(54)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(restaurantClient.getById(41)).thenReturn(restaurant);

        OrderResponse response = orderService.updateStatus(54, OrderStatus.PREPARING);

        assertEquals(OrderStatus.PREPARING, response.getOrderStatus());
        verify(rabbitTemplate).convertAndSend(eq("quickbite.exchange"), eq("order.notification"), any(OrderEvent.class));
    }

    @Test
    void cancelOrderRejectsCancellationAfterPreparationBegins() {
        Order order = baseOrder(55, OrderStatus.PREPARING);
        when(orderRepository.findById(55)).thenReturn(Optional.of(order));

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> orderService.cancelOrder(55));

        assertThat(error.getMessage()).contains("cannot be cancelled");
    }

    @Test
    void reorderFromHistoryCopiesCoordinatesAndItems() {
        Order original = baseOrder(56, OrderStatus.DELIVERED);
        original.setCustomerId(17);
        original.setOrderItems(List.of(OrderItem.builder()
            .order(original)
            .menuItemId(5)
            .name("Paneer Roll")
            .price(120.0)
            .quantity(2)
            .customization("Less spicy")
            .build()));

        RestaurantResponse restaurant = new RestaurantResponse();
        restaurant.setOwnerId(11);

        when(orderRepository.findById(56)).thenReturn(Optional.of(original));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order saved = invocation.getArgument(0);
            saved.setOrderId(1056);
            return saved;
        });
        when(restaurantClient.getById(41)).thenReturn(restaurant);

        OrderResponse response = orderService.reorderFromHistory(56, 17);

        assertEquals(1056, response.getOrderId());
        assertEquals(23.2333, response.getDeliveryLatitude());
        assertEquals(77.4333, response.getDeliveryLongitude());
        assertEquals(1, response.getOrderItems().size());
        assertEquals("Paneer Roll", response.getOrderItems().get(0).getName());
    }

    @Test
    void getActiveOrdersFiltersDeliveredAndCancelledOrders() {
        Order preparing = baseOrder(57, OrderStatus.PREPARING);
        Order delivered = baseOrder(58, OrderStatus.DELIVERED);
        Order cancelled = baseOrder(59, OrderStatus.CANCELLED);

        when(orderRepository.findByCustomerIdOrderByOrderDateDesc(17))
            .thenReturn(List.of(preparing, delivered, cancelled));

        List<OrderResponse> result = orderService.getActiveOrders(17);

        assertEquals(1, result.size());
        assertEquals(57, result.get(0).getOrderId());
    }

    private PlaceOrderRequest placeOrderRequest() {
        CartItemDto item = new CartItemDto();
        item.setMenuItemId(5);
        item.setName("Paneer Roll");
        item.setPrice(120.0);
        item.setQuantity(2);
        item.setCustomization("Less spicy");

        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setRestaurantId(41);
        request.setItems(List.of(item));
        request.setTotalAmount(240.0);
        request.setDiscountAmount(20.0);
        request.setFinalAmount(220.0);
        request.setModeOfPayment("COD");
        request.setDeliveryAddress("Church Road, Bhopal");
        request.setDeliveryLatitude(23.2333);
        request.setDeliveryLongitude(77.4333);
        request.setSpecialInstructions("Call on arrival");
        request.setPromoCode("SAVE20");
        return request;
    }

    private Order baseOrder(Integer orderId, OrderStatus status) {
        return Order.builder()
            .orderId(orderId)
            .customerId(17)
            .restaurantId(41)
            .totalAmount(240.0)
            .discountAmount(20.0)
            .finalAmount(220.0)
            .modeOfPayment("COD")
            .orderStatus(status)
            .orderDate(LocalDateTime.now().minusMinutes(15))
            .estimatedDelivery(LocalDateTime.now().plusMinutes(30))
            .deliveryAddress("Church Road, Bhopal")
            .deliveryLatitude(23.2333)
            .deliveryLongitude(77.4333)
            .specialInstructions("Call on arrival")
            .promoCode("SAVE20")
            .orderItems(List.of())
            .build();
    }
}
