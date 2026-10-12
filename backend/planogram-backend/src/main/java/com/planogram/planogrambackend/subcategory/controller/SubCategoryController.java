package com.planogram.planogrambackend.subcategory.controller;

import com.planogram.planogrambackend.subcategory.dto.request.SubCategoryRequest;
import com.planogram.planogrambackend.subcategory.dto.response.SubCategoryResponse;
import com.planogram.planogrambackend.subcategory.service.SubCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubCategoryController {

    private final SubCategoryService subCategoryService;

    @PostMapping("/categories/{categoryId}/subcategories")
    public ResponseEntity<SubCategoryResponse> createSubCategory(
            @PathVariable String categoryId,
            @RequestBody SubCategoryRequest request
    ) {
        return ResponseEntity.ok(
                subCategoryService.createSubCategory(
                        categoryId,
                        request
                )
        );
    }

    @GetMapping("/categories/{categoryId}/subcategories")
    public ResponseEntity<List<SubCategoryResponse>>
    getSubCategoriesByCategory(
            @PathVariable String categoryId
    ) {
        return ResponseEntity.ok(
                subCategoryService
                        .getSubCategoriesByCategory(categoryId)
        );
    }

    @GetMapping("/subcategories/{id}")
    public ResponseEntity<SubCategoryResponse> getSubCategoryById(
            @PathVariable String id
    ) {
        return ResponseEntity.ok(
                subCategoryService.getSubCategoryById(id)
        );
    }

    @PutMapping("/subcategories/{id}")
    public ResponseEntity<SubCategoryResponse> updateSubCategory(
            @PathVariable String id,
            @RequestBody SubCategoryRequest request
    ) {
        return ResponseEntity.ok(
                subCategoryService.updateSubCategory(
                        id,
                        request
                )
        );
    }
}