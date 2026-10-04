package com.planogram.planogrambackend.subcategory.service;

import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.subcategory.dto.request.SubCategoryRequest;
import com.planogram.planogrambackend.subcategory.dto.response.SubCategoryResponse;
import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import com.planogram.planogrambackend.subcategory.mapper.SubCategoryMapper;
import com.planogram.planogrambackend.subcategory.repository.SubCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SubCategoryServiceImpl implements SubCategoryService {

    private final SubCategoryRepository subCategoryRepository;
    private final CategoryRepository categoryRepository;
    private final SubCategoryMapper subCategoryMapper;

    @Override
    public SubCategoryResponse createSubCategory(
            String categoryId,
            SubCategoryRequest request
    ) {

        String orgId = TenantContext.getTenantId();

        Category category = categoryRepository
                .findByCategoryIdAndOrgId(categoryId, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );

        if (request.getSubCategoryName() == null ||
                request.getSubCategoryName().trim().isEmpty()) {

            throw new RuntimeException(
                    "SubCategory name is required"
            );
        }

        String name = request.getSubCategoryName().trim();

        if (subCategoryRepository
                .existsByCategory_CategoryIdAndSubCategoryNameAndOrgId(
                        categoryId,
                        name,
                        orgId
                )) {

            throw new RuntimeException(
                    "SubCategory already exists: " + name
            );
        }

        SubCategory subCategory =
                subCategoryMapper.toEntity(request);

        subCategory.setSubCategoryId(
                UUID.randomUUID().toString()
        );

        subCategory.setOrgId(orgId);
        subCategory.setCategory(category);

        if (subCategory.getIsActive() == null) {
            subCategory.setIsActive(true);
        }

        SubCategory saved =
                subCategoryRepository.save(subCategory);

        return subCategoryMapper.toResponse(saved);
    }

    @Override
    public List<SubCategoryResponse> getSubCategoriesByCategory(
            String categoryId
    ) {

        String orgId = TenantContext.getTenantId();

        categoryRepository
                .findByCategoryIdAndOrgId(categoryId, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );

        return subCategoryRepository
                .findAllByCategory_CategoryIdAndOrgId(
                        categoryId,
                        orgId
                )
                .stream()
                .map(subCategoryMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public SubCategoryResponse getSubCategoryById(String id) {

        String orgId = TenantContext.getTenantId();

        SubCategory subCategory =
                subCategoryRepository
                        .findBySubCategoryIdAndOrgId(id, orgId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "SubCategory not found"
                                )
                        );

        return subCategoryMapper.toResponse(subCategory);
    }

    @Override
    public SubCategoryResponse updateSubCategory(
            String id,
            SubCategoryRequest request
    ) {

        String orgId = TenantContext.getTenantId();

        SubCategory subCategory =
                subCategoryRepository
                        .findBySubCategoryIdAndOrgId(id, orgId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "SubCategory not found"
                                )
                        );

        if (request.getSubCategoryName() != null &&
                !request.getSubCategoryName().trim().isEmpty()) {

            String newName =
                    request.getSubCategoryName().trim();

            String categoryId =
                    subCategory.getCategory().getCategoryId();

            boolean duplicate =
                    subCategoryRepository
                            .existsByCategory_CategoryIdAndSubCategoryNameAndOrgId(
                                    categoryId,
                                    newName,
                                    orgId
                            );

            if (duplicate &&
                    !newName.equalsIgnoreCase(
                            subCategory.getSubCategoryName()
                    )) {

                throw new RuntimeException(
                        "SubCategory already exists: " + newName
                );
            }
        }

        subCategoryMapper.updateEntityFromRequest(
                request,
                subCategory
        );

        if (subCategory.getSubCategoryName() != null) {
            subCategory.setSubCategoryName(
                    subCategory.getSubCategoryName().trim()
            );
        }

        SubCategory updated =
                subCategoryRepository.save(subCategory);

        return subCategoryMapper.toResponse(updated);
    }
}