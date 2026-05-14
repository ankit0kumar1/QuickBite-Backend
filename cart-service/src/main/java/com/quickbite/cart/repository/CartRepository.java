// repository/CartRepository.java
package com.quickbite.cart.repository;

import com.quickbite.cart.entity.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CartRepository
        extends JpaRepository<Cart, Integer> {

    Optional<Cart> findByCustomerId(Integer customerId);

    boolean existsByCustomerId(Integer customerId);

    void deleteByCustomerId(Integer customerId);
}