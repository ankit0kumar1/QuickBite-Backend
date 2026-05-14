package com.quickbite.order.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.order.dto.OrderResponse;
import com.quickbite.order.dto.PlaceOrderRequest;
import com.quickbite.order.entity.Order.OrderStatus;
import com.quickbite.order.service.OrderService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private OrderService orderService;

    @InjectMocks
    private OrderController controller;

    @Test
    void placeOrderUsesHeaderCustomerId() {
        PlaceOrderRequest request = new PlaceOrderRequest();
        OrderResponse response = OrderResponse.builder().orderId(9).customerId(40).build();
        when(orderService.placeOrder(40, request)).thenReturn(response);

        ResponseEntity<OrderResponse> entity = controller.placeOrder(request, 40);

        assertEquals(HttpStatus.OK, entity.getStatusCode());
        assertEquals(9, entity.getBody().getOrderId());
        verify(orderService).placeOrder(40, request);
    }

    @Test
    void getActiveOrdersDelegatesToService() {
        when(orderService.getActiveOrders(40)).thenReturn(List.of(
            OrderResponse.builder().orderId(1).build(),
            OrderResponse.builder().orderId(2).build()
        ));

        ResponseEntity<List<OrderResponse>> entity = controller.getActiveOrders(40);

        assertEquals(2, entity.getBody().size());
    }

    @Test
    void updateStatusDelegatesOrderStatusEnum() {
        OrderResponse response = OrderResponse.builder().orderId(9).orderStatus(OrderStatus.PREPARING).build();
        when(orderService.updateStatus(9, OrderStatus.PREPARING)).thenReturn(response);

        ResponseEntity<OrderResponse> entity = controller.updateStatus(9, OrderStatus.PREPARING);

        assertEquals(OrderStatus.PREPARING, entity.getBody().getOrderStatus());
    }

    @Test
    void reorderUsesCustomerHeader() {
        OrderResponse response = OrderResponse.builder().orderId(101).customerId(40).build();
        when(orderService.reorderFromHistory(9, 40)).thenReturn(response);

        ResponseEntity<OrderResponse> entity = controller.reorder(9, 40);

        assertEquals(101, entity.getBody().getOrderId());
        verify(orderService).reorderFromHistory(9, 40);
    }

    @Test
    void remainingEndpointsDelegateToService() {
        OrderResponse response = OrderResponse.builder().orderId(9).customerId(40).restaurantId(10).build();
        List<OrderResponse> list = List.of(response);

        when(orderService.getOrderById(9)).thenReturn(response);
        when(orderService.getOrdersByCustomer(40)).thenReturn(list);
        when(orderService.getAvailableForDelivery()).thenReturn(list);
        when(orderService.assignDeliveryAgent(9, 7)).thenReturn(response);
        when(orderService.getOrdersByRestaurant(10)).thenReturn(list);
        when(orderService.cancelOrder(9)).thenReturn(response);
        when(orderService.getOrderCount(10)).thenReturn(5L);

        assertEquals(response, controller.getById(9).getBody());
        assertEquals(list, controller.getMyOrders(40).getBody());
        assertEquals(list, controller.getAvailableForDelivery().getBody());
        assertEquals(response, controller.assignDeliveryAgent(9, 7).getBody());
        assertEquals(list, controller.getByRestaurant(10).getBody());
        assertEquals(response, controller.cancelOrder(9).getBody());
        assertEquals(5L, controller.getCount(10).getBody());
    }
}
