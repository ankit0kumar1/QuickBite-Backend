// dto/MenuCategoryResponse.java
package com.quickbite.menu.dto;

import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MenuCategoryResponse {
    private Integer categoryId;
    private Integer restaurantId;
    private String  name;
    private String  description;
    private String  imageUrl;
    private Integer displayOrder;
}