// repository/DeliveryAssignmentRepository.java
package com.quickbite.delivery.repository;

import com.quickbite.delivery.entity.DeliveryAssignment;
import com.quickbite.delivery.entity.DeliveryAssignment
        .DeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryAssignmentRepository
        extends JpaRepository<DeliveryAssignment, Integer> {

    Optional<DeliveryAssignment> findByOrderId(
            Integer orderId);

    List<DeliveryAssignment> findByAgentId(
            Integer agentId);

    List<DeliveryAssignment> findByCustomerId(
            Integer customerId);

    List<DeliveryAssignment> findByStatus(
            DeliveryStatus status);

    List<DeliveryAssignment> findByAgentIdAndStatus(
            Integer agentId, DeliveryStatus status);

    boolean existsByOrderId(Integer orderId);
}