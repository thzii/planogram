package com.planogram.planogrambackend.category.service;

import com.planogram.planogrambackend.category.dto.request.CategoryRequest;
import com.planogram.planogrambackend.category.dto.response.CategoryResponse;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.mapper.CategoryMapper;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        String categoryName = requireName(request == null ? null : request.getCategoryName());
        if (categoryRepository.existsByCategoryName(categoryName)) {
            throw new RuntimeException("Category already exists: " + categoryName);
        }

        Category category = categoryMapper.toEntity(request);
        category.setCategoryId(UUID.randomUUID().toString());
        category.setCategoryName(categoryName);
        category.setDescription(trimToNull(category.getDescription()));
        if (category.getIsActive() == null) {
            category.setIsActive(true);
        }
        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Override
    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAll().stream().map(categoryMapper::toResponse).toList();
    }

    @Override
    public CategoryResponse getCategoryById(String id) {
        return categoryMapper.toResponse(categoryRepository.findByCategoryId(id)
                .orElseThrow(() -> new RuntimeException("Category not found")));
    }

    @Override
    @Transactional
    public CategoryResponse updateCategory(String id, CategoryRequest request) {
        Category category = categoryRepository.findByCategoryId(id)
                .orElseThrow(() -> new RuntimeException("Category not found"));
        String categoryName = requireName(request == null ? null : request.getCategoryName());
        if (categoryRepository.existsByCategoryNameAndCategoryIdNot(categoryName, id)) {
            throw new RuntimeException("Category already exists: " + categoryName);
        }

        categoryMapper.updateEntityFromRequest(request, category);
        category.setCategoryName(categoryName);
        category.setDescription(trimToNull(category.getDescription()));
        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    private String requireName(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw new RuntimeException("Category name is required");
        }
        return normalized;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
