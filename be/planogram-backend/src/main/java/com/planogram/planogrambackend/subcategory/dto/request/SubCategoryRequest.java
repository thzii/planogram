package com.planogram.planogrambackend.subcategory.dto.request;

import lombok.Data;

@Data
public class SubCategoryRequest {

    private String subCategoryName;

    private Boolean isActive;
}