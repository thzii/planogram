package com.planogram.planogrambackend.category.mapper;

import com.planogram.planogrambackend.category.dto.request.CategoryRequest;
import com.planogram.planogrambackend.category.dto.response.CategoryResponse;
import com.planogram.planogrambackend.category.entity.Category;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface CategoryMapper {

    Category toEntity(CategoryRequest request);

    CategoryResponse toResponse(Category entity);

    void updateEntityFromRequest(
            CategoryRequest request,
            @MappingTarget Category entity
    );
}