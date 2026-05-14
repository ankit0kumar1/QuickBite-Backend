// controller/MenuController.java
// MenuController has no user-specific endpoints
// so NO header changes needed — stays exactly the same!
// Just delete the security folder and remove security from pom.xml
package com.quickbite.menu.controller;

import com.quickbite.menu.dto.*;
import com.quickbite.menu.service.MenuService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/menu")
@RequiredArgsConstructor
public class MenuController {

    private final MenuService menuService;

    @PostMapping("/categories")
    public ResponseEntity<MenuCategoryResponse> addCategory(
            @Valid @RequestBody MenuCategoryRequest request) {
        return ResponseEntity.ok(
            menuService.addCategory(request));
    }

    @GetMapping("/categories/restaurant/{restaurantId}")
    public ResponseEntity<List<MenuCategoryResponse>>
            getCategoriesByRestaurant(
                @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            menuService.getCategoriesByRestaurant(restaurantId));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<MenuCategoryResponse> updateCategory(
            @PathVariable Integer id,
            @Valid @RequestBody MenuCategoryRequest request) {
        return ResponseEntity.ok(
            menuService.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<String> deleteCategory(
            @PathVariable Integer id) {
        menuService.deleteCategory(id);
        return ResponseEntity.ok("Category deleted");
    }

    @PostMapping("/items")
    public ResponseEntity<MenuItemResponse> addItem(
            @Valid @RequestBody MenuItemRequest request) {
        return ResponseEntity.ok(
            menuService.addItem(request));
    }

    @GetMapping("/items/restaurant/{restaurantId}")
    public ResponseEntity<List<MenuItemResponse>>
            getItemsByRestaurant(
                @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            menuService.getItemsByRestaurant(restaurantId));
    }

    @GetMapping("/items/category/{categoryId}")
    public ResponseEntity<List<MenuItemResponse>>
            getItemsByCategory(
                @PathVariable Integer categoryId) {
        return ResponseEntity.ok(
            menuService.getItemsByCategory(categoryId));
    }

    @GetMapping("/items/{id}")
    public ResponseEntity<MenuItemResponse> getItemById(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            menuService.getItemById(id));
    }

    @PutMapping("/items/{id}")
    public ResponseEntity<MenuItemResponse> updateItem(
            @PathVariable Integer id,
            @Valid @RequestBody MenuItemRequest request) {
        return ResponseEntity.ok(
            menuService.updateItem(id, request));
    }

    @PutMapping("/items/{id}/toggle")
    public ResponseEntity<MenuItemResponse> toggleAvailability(
            @PathVariable Integer id) {
        return ResponseEntity.ok(
            menuService.toggleAvailability(id));
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<String> deleteItem(
            @PathVariable Integer id) {
        menuService.deleteItem(id);
        return ResponseEntity.ok("Item deleted");
    }

    @GetMapping("/items/restaurant/{restaurantId}/veg")
    public ResponseEntity<List<MenuItemResponse>> getVegItems(
            @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            menuService.getVegItems(restaurantId));
    }

    @GetMapping("/items/search")
    public ResponseEntity<List<MenuItemResponse>> searchItems(
            @RequestParam String name) {
        return ResponseEntity.ok(
            menuService.searchItems(name));
    }

    @GetMapping("/items/restaurant/{restaurantId}/available")
    public ResponseEntity<List<MenuItemResponse>>
            getAvailableItems(
                @PathVariable Integer restaurantId) {
        return ResponseEntity.ok(
            menuService.getAvailableItems(restaurantId));
    }
}