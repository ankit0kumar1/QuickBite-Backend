// repository/MenuItemRepository.java
package com.quickbite.menu.repository;

import com.quickbite.menu.entity.MenuItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MenuItemRepository
        extends JpaRepository<MenuItem, Integer> {

    List<MenuItem> findByRestaurantId(Integer restaurantId);

    List<MenuItem> findByCategoryId(Integer categoryId);

    List<MenuItem> findByRestaurantIdAndIsVeg(
            Integer restaurantId, Boolean isVeg);

    List<MenuItem> findByRestaurantIdAndIsAvailable(
            Integer restaurantId, Boolean isAvailable);

    List<MenuItem> findByNameContainingIgnoreCase(String name);

    List<MenuItem> findByRestaurantIdAndCategoryId(
            Integer restaurantId, Integer categoryId);

    void deleteByCategoryId(Integer categoryId);
}