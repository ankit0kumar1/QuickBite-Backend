// service/MenuServiceImpl.java
package com.quickbite.menu.service;

import com.quickbite.menu.dto.*;
import com.quickbite.menu.entity.MenuCategory;
import com.quickbite.menu.entity.MenuItem;
import com.quickbite.menu.repository.MenuCategoryRepository;
import com.quickbite.menu.repository.MenuItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MenuServiceImpl implements MenuService {

    private final MenuCategoryRepository categoryRepository;
    private final MenuItemRepository     itemRepository;

    // ─── Category Operations ───────────────────────────

    @Override
    public MenuCategoryResponse addCategory(
            MenuCategoryRequest request) {
        MenuCategory category = MenuCategory.builder()
                .restaurantId(request.getRestaurantId())
                .name(request.getName())
                .description(request.getDescription())
                .imageUrl(request.getImageUrl())
                .displayOrder(request.getDisplayOrder())
                .build();
        return toCategoryResponse(
            categoryRepository.save(category));
    }

    @Override
    public List<MenuCategoryResponse> getCategoriesByRestaurant(
            Integer restaurantId) {
        return categoryRepository
            .findByRestaurantIdOrderByDisplayOrderAsc(
                restaurantId)
            .stream()
            .map(this::toCategoryResponse)
            .collect(Collectors.toList());
    }

    @Override
    public MenuCategoryResponse updateCategory(
            Integer id, MenuCategoryRequest request) {
        MenuCategory cat = findCategoryById(id);
        cat.setName(request.getName());
        cat.setDescription(request.getDescription());
        cat.setImageUrl(request.getImageUrl());
        cat.setDisplayOrder(request.getDisplayOrder());
        return toCategoryResponse(categoryRepository.save(cat));
    }

    @Override
    public void deleteCategory(Integer id) {
        // Delete all items in this category first
        itemRepository.deleteByCategoryId(id);
        categoryRepository.delete(findCategoryById(id));
    }

    // ─── Item Operations ───────────────────────────────

    @Override
    public MenuItemResponse addItem(MenuItemRequest request) {
        MenuItem item = MenuItem.builder()
                .restaurantId(request.getRestaurantId())
                .categoryId(request.getCategoryId())
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .discountedPrice(request.getDiscountedPrice())
                .imageUrl(request.getImageUrl())
                .isVeg(request.getIsVeg())
                .isAvailable(request.getIsAvailable())
                .calories(request.getCalories())
                .tags(request.getTags())
                .rating(0.0)
                .build();
        return toItemResponse(itemRepository.save(item));
    }

    @Override
    public List<MenuItemResponse> getItemsByRestaurant(
            Integer restaurantId) {
        return itemRepository
            .findByRestaurantId(restaurantId)
            .stream()
            .map(this::toItemResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<MenuItemResponse> getItemsByCategory(
            Integer categoryId) {
        return itemRepository
            .findByCategoryId(categoryId)
            .stream()
            .map(this::toItemResponse)
            .collect(Collectors.toList());
    }

    @Override
    public MenuItemResponse getItemById(Integer id) {
        return toItemResponse(findItemById(id));
    }

    @Override
    public MenuItemResponse updateItem(
            Integer id, MenuItemRequest request) {
        MenuItem item = findItemById(id);
        item.setName(request.getName());
        item.setDescription(request.getDescription());
        item.setPrice(request.getPrice());
        item.setDiscountedPrice(request.getDiscountedPrice());
        item.setImageUrl(request.getImageUrl());
        item.setIsVeg(request.getIsVeg());
        item.setIsAvailable(request.getIsAvailable());
        item.setCalories(request.getCalories());
        item.setTags(request.getTags());
        item.setCategoryId(request.getCategoryId());
        return toItemResponse(itemRepository.save(item));
    }

    @Override
    public MenuItemResponse toggleAvailability(Integer id) {
        MenuItem item = findItemById(id);
        item.setIsAvailable(!item.getIsAvailable());
        return toItemResponse(itemRepository.save(item));
    }

    @Override
    public void deleteItem(Integer id) {
        itemRepository.delete(findItemById(id));
    }

    @Override
    public List<MenuItemResponse> getVegItems(
            Integer restaurantId) {
        return itemRepository
            .findByRestaurantIdAndIsVeg(restaurantId, true)
            .stream()
            .map(this::toItemResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<MenuItemResponse> searchItems(String name) {
        return itemRepository
            .findByNameContainingIgnoreCase(name)
            .stream()
            .map(this::toItemResponse)
            .collect(Collectors.toList());
    }

    @Override
    public List<MenuItemResponse> getAvailableItems(
            Integer restaurantId) {
        return itemRepository
            .findByRestaurantIdAndIsAvailable(
                restaurantId, true)
            .stream()
            .map(this::toItemResponse)
            .collect(Collectors.toList());
    }

    // ─── Helpers ──────────────────────────────────────

    private MenuCategory findCategoryById(Integer id) {
        return categoryRepository.findById(id)
            .orElseThrow(() -> new RuntimeException(
                "Category not found: " + id));
    }

    private MenuItem findItemById(Integer id) {
        return itemRepository.findById(id)
            .orElseThrow(() -> new RuntimeException(
                "Menu item not found: " + id));
    }

    private MenuCategoryResponse toCategoryResponse(
            MenuCategory c) {
        return MenuCategoryResponse.builder()
                .categoryId(c.getCategoryId())
                .restaurantId(c.getRestaurantId())
                .name(c.getName())
                .description(c.getDescription())
                .imageUrl(c.getImageUrl())
                .displayOrder(c.getDisplayOrder())
                .build();
    }

    private MenuItemResponse toItemResponse(MenuItem i) {
        return MenuItemResponse.builder()
                .itemId(i.getItemId())
                .restaurantId(i.getRestaurantId())
                .categoryId(i.getCategoryId())
                .name(i.getName())
                .description(i.getDescription())
                .price(i.getPrice())
                .discountedPrice(i.getDiscountedPrice())
                .imageUrl(i.getImageUrl())
                .isVeg(i.getIsVeg())
                .isAvailable(i.getIsAvailable())
                .rating(i.getRating())
                .calories(i.getCalories())
                .tags(i.getTags())
                .build();
    }
}