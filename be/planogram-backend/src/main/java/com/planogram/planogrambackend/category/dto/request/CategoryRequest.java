package com.planogram.planogrambackend.category.dto.request;

import lombok.Data;

@Data
public class CategoryRequest {

    private String categoryName;

    private Boolean isActive;
}