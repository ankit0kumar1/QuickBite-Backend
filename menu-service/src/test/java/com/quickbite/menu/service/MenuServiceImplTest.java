package com.quickbite.menu.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.menu.dto.MenuCategoryRequest;
import com.quickbite.menu.dto.MenuCategoryResponse;
import com.quickbite.menu.dto.MenuItemRequest;
import com.quickbite.menu.dto.MenuItemResponse;
import com.quickbite.menu.entity.MenuCategory;
import com.quickbite.menu.entity.MenuItem;
import com.quickbite.menu.repository.MenuCategoryRepository;
import com.quickbite.menu.repository.MenuItemRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MenuServiceImplTest {

    @Mock
    private MenuCategoryRepository categoryRepository;

    @Mock
    private MenuItemRepository itemRepository;

    @InjectMocks
    private MenuServiceImpl menuService;

    @Test
    void addCategoryPersistsCategory() {
        MenuCategoryRequest request = categoryRequest();
        when(categoryRepository.save(any(MenuCategory.class))).thenAnswer(invocation -> {
            MenuCategory category = invocation.getArgument(0);
            category.setCategoryId(8);
            return category;
        });

        MenuCategoryResponse response = menuService.addCategory(request);

        assertEquals(8, response.getCategoryId());
        assertEquals("Main Course", response.getName());
    }

    @Test
    void updateCategoryCopiesFields() {
        MenuCategory existing = MenuCategory.builder()
            .categoryId(8)
            .restaurantId(41)
            .name("Starters")
            .description("Old")
            .displayOrder(1)
            .build();
        MenuCategoryRequest request = categoryRequest();
        request.setName("Main Course");
        request.setDescription("Updated");
        request.setDisplayOrder(2);

        when(categoryRepository.findById(8)).thenReturn(Optional.of(existing));
        when(categoryRepository.save(any(MenuCategory.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MenuCategoryResponse response = menuService.updateCategory(8, request);

        assertEquals("Main Course", response.getName());
        assertEquals("Updated", response.getDescription());
        assertEquals(2, response.getDisplayOrder());
    }

    @Test
    void deleteCategoryDeletesItemsFirstThenCategory() {
        MenuCategory existing = MenuCategory.builder().categoryId(8).restaurantId(41).name("Starters").build();
        when(categoryRepository.findById(8)).thenReturn(Optional.of(existing));

        menuService.deleteCategory(8);

        verify(itemRepository).deleteByCategoryId(8);
        verify(categoryRepository).delete(existing);
    }

    @Test
    void toggleAvailabilityFlipsMenuItemFlag() {
        MenuItem item = menuItem(12);
        item.setIsAvailable(true);

        when(itemRepository.findById(12)).thenReturn(Optional.of(item));
        when(itemRepository.save(any(MenuItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MenuItemResponse response = menuService.toggleAvailability(12);

        assertEquals(false, response.getIsAvailable());
    }

    @Test
    void getAvailableItemsMapsRepositoryResults() {
        when(itemRepository.findByRestaurantIdAndIsAvailable(41, true))
            .thenReturn(List.of(menuItem(12), menuItem(13)));

        List<MenuItemResponse> result = menuService.getAvailableItems(41);

        assertEquals(2, result.size());
    }

    @Test
    void categoryAndItemQueriesMapRepositoryResults() {
        MenuCategory category = MenuCategory.builder()
            .categoryId(8)
            .restaurantId(41)
            .name("Main Course")
            .description("Best")
            .displayOrder(1)
            .build();
        MenuItem item = menuItem(12);

        when(categoryRepository.findByRestaurantIdOrderByDisplayOrderAsc(41)).thenReturn(List.of(category));
        when(itemRepository.findByRestaurantId(41)).thenReturn(List.of(item));
        when(itemRepository.findByCategoryId(8)).thenReturn(List.of(item));
        when(itemRepository.findByRestaurantIdAndIsVeg(41, true)).thenReturn(List.of(item));
        when(itemRepository.findByNameContainingIgnoreCase("paneer")).thenReturn(List.of(item));
        when(itemRepository.findById(12)).thenReturn(Optional.of(item));

        assertEquals(1, menuService.getCategoriesByRestaurant(41).size());
        assertEquals(1, menuService.getItemsByRestaurant(41).size());
        assertEquals(1, menuService.getItemsByCategory(8).size());
        assertEquals(1, menuService.getVegItems(41).size());
        assertEquals(1, menuService.searchItems("paneer").size());
        assertEquals("Paneer Roll", menuService.getItemById(12).getName());
    }

    @Test
    void addUpdateAndDeleteItemUseRepository() {
        MenuItemRequest request = itemRequest();
        MenuItem existing = menuItem(12);

        when(itemRepository.save(any(MenuItem.class))).thenAnswer(invocation -> {
            MenuItem item = invocation.getArgument(0);
            if (item.getItemId() == null) {
                item.setItemId(12);
            }
            return item;
        });
        when(itemRepository.findById(12)).thenReturn(Optional.of(existing));

        assertEquals(12, menuService.addItem(request).getItemId());
        assertEquals("Paneer Roll", menuService.updateItem(12, request).getName());

        menuService.deleteItem(12);
        verify(itemRepository).delete(existing);
    }

    @Test
    void categoryLookupThrowsWhenMissing() {
        when(categoryRepository.findById(404)).thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> menuService.updateCategory(404, categoryRequest()));

        assertThat(error.getMessage()).contains("Category not found");
    }

    @Test
    void getItemByIdThrowsWhenMissing() {
        when(itemRepository.findById(12)).thenReturn(Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class,
            () -> menuService.getItemById(12));

        assertThat(error.getMessage()).contains("Menu item not found");
    }

    private MenuCategoryRequest categoryRequest() {
        MenuCategoryRequest request = new MenuCategoryRequest();
        request.setRestaurantId(41);
        request.setName("Main Course");
        request.setDescription("Best dishes");
        request.setDisplayOrder(1);
        return request;
    }

    private MenuItem menuItem(Integer id) {
        return MenuItem.builder()
            .itemId(id)
            .restaurantId(41)
            .categoryId(8)
            .name("Paneer Roll")
            .description("Tasty")
            .price(120.0)
            .discountedPrice(99.0)
            .isVeg(true)
            .isAvailable(true)
            .rating(4.4)
            .calories(280)
            .tags("popular")
            .build();
    }

    private MenuItemRequest itemRequest() {
        MenuItemRequest request = new MenuItemRequest();
        request.setRestaurantId(41);
        request.setCategoryId(8);
        request.setName("Paneer Roll");
        request.setDescription("Tasty");
        request.setPrice(120.0);
        request.setDiscountedPrice(99.0);
        request.setIsVeg(true);
        request.setIsAvailable(true);
        request.setCalories(280);
        request.setTags("popular");
        return request;
    }
}
