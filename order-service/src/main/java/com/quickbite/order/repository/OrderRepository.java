// repository/OrderRepository.java
package com.quickbite.order.repository;

import com.quickbite.order.entity.Order;
import com.quickbite.order.entity.Order.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository
        extends JpaRepository<Order, Integer> {

    List<Order> findAllByOrderByOrderDateDesc();

    List<Order> findByCustomerIdOrderByOrderDateDesc(
            Integer customerId);

    List<Order> findByRestaurantIdOrderByOrderDateDesc(
            Integer restaurantId);

    List<Order> findByOrderStatus(OrderStatus status);

    List<Order> findByOrderStatusAndDeliveryAgentIdIsNull(
            OrderStatus status);

    List<Order> findByCustomerIdAndOrderStatus(
            Integer customerId, OrderStatus status);

    List<Order> findByDeliveryAgentId(
            Integer deliveryAgentId);

    long countByRestaurantId(Integer restaurantId);
}
