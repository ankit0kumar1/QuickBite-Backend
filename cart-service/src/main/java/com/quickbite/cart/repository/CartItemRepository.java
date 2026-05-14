// repository/CartItemRepository.java
package com.quickbite.cart.repository;

import com.quickbite.cart.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository
        extends JpaRepository<CartItem, Integer> {

    List<CartItem> findByCartCartId(Integer cartId);

    Optional<CartItem> findByCartCartIdAndMenuItemId(
            Integer cartId, Integer menuItemId);

    void deleteByCartCartId(Integer cartId);
}