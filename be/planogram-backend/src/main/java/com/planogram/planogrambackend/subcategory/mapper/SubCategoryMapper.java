package com.planogram.planogrambackend.subcategory.mapper;

import com.planogram.planogrambackend.subcategory.dto.request.SubCategoryRequest;
import com.planogram.planogrambackend.subcategory.dto.response.SubCategoryResponse;
import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface SubCategoryMapper {

    @Mapping(
            target = "categoryId",
            source = "category.categoryId"
    )
    SubCategoryResponse toResponse(SubCategory entity);

    SubCategory toEntity(SubCategoryRequest request);

    void updateEntityFromRequest(
            SubCategoryRequest request,
            @MappingTarget SubCategory entity
    );
}