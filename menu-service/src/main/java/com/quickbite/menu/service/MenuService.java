// service/MenuService.java
package com.quickbite.menu.service;

import com.quickbite.menu.dto.*;
import java.util.List;

public interface MenuService {

    // Category operations
    MenuCategoryResponse addCategory(
            MenuCategoryRequest request);

    List<MenuCategoryResponse> getCategoriesByRestaurant(
            Integer restaurantId);

    MenuCategoryResponse updateCategory(
            Integer id, MenuCategoryRequest request);

    void deleteCategory(Integer id);

    // Item operations
    MenuItemResponse addItem(MenuItemRequest request);

    List<MenuItemResponse> getItemsByRestaurant(
            Integer restaurantId);

    List<MenuItemResponse> getItemsByCategory(
            Integer categoryId);

    MenuItemResponse getItemById(Integer id);

    MenuItemResponse updateItem(
            Integer id, MenuItemRequest request);

    MenuItemResponse toggleAvailability(Integer id);

    void deleteItem(Integer id);

    // Filter operations
    List<MenuItemResponse> getVegItems(Integer restaurantId);

    List<MenuItemResponse> searchItems(String name);

    List<MenuItemResponse> getAvailableItems(
            Integer restaurantId);
}