package com.planogram.planogrambackend.subcategory.service;

import com.planogram.planogrambackend.subcategory.dto.request.SubCategoryRequest;
import com.planogram.planogrambackend.subcategory.dto.response.SubCategoryResponse;

import java.util.List;

public interface SubCategoryService {

    SubCategoryResponse createSubCategory(
            String categoryId,
            SubCategoryRequest request
    );

    List<SubCategoryResponse> getSubCategoriesByCategory(
            String categoryId
    );

    SubCategoryResponse getSubCategoryById(String id);

    SubCategoryResponse updateSubCategory(
            String id,
            SubCategoryRequest request
    );
}