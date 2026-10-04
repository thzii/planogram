package com.planogram.planogrambackend.subcategory.dto.response;

import lombok.Data;

@Data
public class SubCategoryResponse {

    private String subCategoryId;

    private String categoryId;

    private String subCategoryName;

    private Boolean isActive;
}