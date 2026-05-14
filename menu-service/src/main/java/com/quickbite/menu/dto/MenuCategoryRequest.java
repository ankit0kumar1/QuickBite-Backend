// dto/MenuCategoryRequest.java
package com.quickbite.menu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MenuCategoryRequest {

    @NotNull(message = "Restaurant ID is required")
    private Integer restaurantId;

    @NotBlank(message = "Category name is required")
    private String name;

    private String  description;
    private String  imageUrl;
    private Integer displayOrder = 0;
}