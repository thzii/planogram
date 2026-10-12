package com.planogram.planogrambackend.category.dto.response;

import lombok.Data;

@Data
public class CategoryResponse {

    private String categoryId;

    private String categoryName;

    private String description;

    private Boolean isActive;
}
