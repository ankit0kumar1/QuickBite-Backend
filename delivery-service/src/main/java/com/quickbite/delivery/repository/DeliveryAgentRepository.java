// repository/DeliveryAgentRepository.java
package com.quickbite.delivery.repository;

import com.quickbite.delivery.entity.DeliveryAgent;
import com.quickbite.delivery.entity.DeliveryAgent.AgentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryAgentRepository
        extends JpaRepository<DeliveryAgent, Integer> {

    Optional<DeliveryAgent> findByUserId(Integer userId);

    Optional<DeliveryAgent> findByPhone(String phone);

    List<DeliveryAgent> findByStatus(AgentStatus status);

    List<DeliveryAgent> findByIsActive(Boolean isActive);

    boolean existsByUserId(Integer userId);

    boolean existsByPhone(String phone);
}