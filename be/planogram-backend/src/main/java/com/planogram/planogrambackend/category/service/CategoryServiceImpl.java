package com.planogram.planogrambackend.category.service;

import com.planogram.planogrambackend.category.dto.request.CategoryRequest;
import com.planogram.planogrambackend.category.dto.response.CategoryResponse;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.mapper.CategoryMapper;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    @Override
    public CategoryResponse createCategory(CategoryRequest request) {

        String orgId = TenantContext.getTenantId();

        if (request.getCategoryName() == null ||
                request.getCategoryName().trim().isEmpty()) {

            throw new RuntimeException("Category name is required");
        }

        String categoryName = request.getCategoryName().trim();

        if (categoryRepository.existsByCategoryNameAndOrgId(
                categoryName,
                orgId
        )) {
            throw new RuntimeException(
                    "Category already exists: " + categoryName
            );
        }

        Category category = categoryMapper.toEntity(request);

        category.setCategoryId(UUID.randomUUID().toString());
        category.setOrgId(orgId);

        if (category.getIsActive() == null) {
            category.setIsActive(true);
        }

        Category savedCategory = categoryRepository.save(category);

        return categoryMapper.toResponse(savedCategory);
    }

    @Override
    public List<CategoryResponse> getAllCategories() {

        String orgId = TenantContext.getTenantId();

        return categoryRepository.findAllByOrgId(orgId)
                .stream()
                .map(categoryMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public CategoryResponse getCategoryById(String id) {

        String orgId = TenantContext.getTenantId();

        Category category = categoryRepository
                .findByCategoryIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );

        return categoryMapper.toResponse(category);
    }

    @Override
    public CategoryResponse updateCategory(
            String id,
            CategoryRequest request
    ) {

        String orgId = TenantContext.getTenantId();

        Category category = categoryRepository
                .findByCategoryIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );

        if (request.getCategoryName() != null &&
                !request.getCategoryName().trim().isEmpty()) {

            String newName = request.getCategoryName().trim();

            boolean duplicate =
                    categoryRepository.existsByCategoryNameAndOrgId(
                            newName,
                            orgId
                    );

            if (duplicate &&
                    !newName.equalsIgnoreCase(
                            category.getCategoryName()
                    )) {

                throw new RuntimeException(
                        "Category already exists: " + newName
                );
            }
        }

        categoryMapper.updateEntityFromRequest(request, category);

        if (category.getCategoryName() != null) {
            category.setCategoryName(
                    category.getCategoryName().trim()
            );
        }

        Category updatedCategory =
                categoryRepository.save(category);

        return categoryMapper.toResponse(updatedCategory);
    }
}