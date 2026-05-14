package com.quickbite.menu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.menu.dto.MenuCategoryRequest;
import com.quickbite.menu.dto.MenuCategoryResponse;
import com.quickbite.menu.dto.MenuItemRequest;
import com.quickbite.menu.dto.MenuItemResponse;
import com.quickbite.menu.service.MenuService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MenuControllerTest {

    @Mock
    private MenuService menuService;

    @InjectMocks
    private MenuController controller;

    @Test
    void categoryEndpointsDelegateToService() {
        MenuCategoryRequest request = new MenuCategoryRequest();
        MenuCategoryResponse response = MenuCategoryResponse.builder().categoryId(1).restaurantId(10).name("Starters").build();

        when(menuService.addCategory(request)).thenReturn(response);
        when(menuService.getCategoriesByRestaurant(10)).thenReturn(List.of(response));
        when(menuService.updateCategory(1, request)).thenReturn(response);

        assertEquals(response, controller.addCategory(request).getBody());
        assertEquals(List.of(response), controller.getCategoriesByRestaurant(10).getBody());
        assertEquals(response, controller.updateCategory(1, request).getBody());
        assertEquals("Category deleted", controller.deleteCategory(1).getBody());
        verify(menuService).deleteCategory(1);
    }

    @Test
    void itemCrudEndpointsDelegateToService() {
        MenuItemRequest request = new MenuItemRequest();
        MenuItemResponse response = MenuItemResponse.builder().itemId(2).restaurantId(10).categoryId(1).name("Pizza").build();

        when(menuService.addItem(request)).thenReturn(response);
        when(menuService.getItemById(2)).thenReturn(response);
        when(menuService.updateItem(2, request)).thenReturn(response);
        when(menuService.toggleAvailability(2)).thenReturn(response);

        assertEquals(response, controller.addItem(request).getBody());
        assertEquals(response, controller.getItemById(2).getBody());
        assertEquals(response, controller.updateItem(2, request).getBody());
        assertEquals(response, controller.toggleAvailability(2).getBody());
        assertEquals("Item deleted", controller.deleteItem(2).getBody());
        verify(menuService).deleteItem(2);
    }

    @Test
    void itemQueryEndpointsDelegateToService() {
        MenuItemResponse response = MenuItemResponse.builder().itemId(2).restaurantId(10).categoryId(1).name("Pizza").build();
        List<MenuItemResponse> list = List.of(response);

        when(menuService.getItemsByRestaurant(10)).thenReturn(list);
        when(menuService.getItemsByCategory(1)).thenReturn(list);
        when(menuService.getVegItems(10)).thenReturn(list);
        when(menuService.searchItems("piz")).thenReturn(list);
        when(menuService.getAvailableItems(10)).thenReturn(list);

        assertEquals(list, controller.getItemsByRestaurant(10).getBody());
        assertEquals(list, controller.getItemsByCategory(1).getBody());
        assertEquals(list, controller.getVegItems(10).getBody());
        assertEquals(list, controller.searchItems("piz").getBody());
        assertEquals(list, controller.getAvailableItems(10).getBody());
    }
}
