package com.planogram.planogrambackend.subcategory.service;

import com.planogram.planogrambackend.subcategory.dto.request.SubCategoryRequest;
import com.planogram.planogrambackend.subcategory.dto.response.SubCategoryResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Keeps legacy routes explicit without registering a non-canonical JPA model. */
@Service
@Deprecated(forRemoval = true)
public class SubCategoryServiceImpl implements SubCategoryService {

    @Override
    public SubCategoryResponse createSubCategory(String categoryId, SubCategoryRequest request) {
        throw removed();
    }

    @Override
    public List<SubCategoryResponse> getSubCategoriesByCategory(String categoryId) {
        throw removed();
    }

    @Override
    public SubCategoryResponse getSubCategoryById(String id) {
        throw removed();
    }

    @Override
    public SubCategoryResponse updateSubCategory(String id, SubCategoryRequest request) {
        throw removed();
    }

    private ResponseStatusException removed() {
        return new ResponseStatusException(HttpStatus.GONE,
                "SubCategory is not part of the canonical catalog; use Category on Product");
    }
}
