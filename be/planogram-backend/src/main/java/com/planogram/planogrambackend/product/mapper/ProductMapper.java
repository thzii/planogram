package com.planogram.planogrambackend.product.mapper;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.dto.response.ProductResponse;
import com.planogram.planogrambackend.product.entity.Product;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    @Mapping(target = "brand", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "subCategory", ignore = true)
    @Mapping(target = "referenceImageUrl", ignore = true)
    @Mapping(target = "referenceImages", ignore = true)
    Product toEntity(ProductRequest request);

    @Mapping(target = "brandId", source = "brand.brandId")
    @Mapping(target = "brandName", source = "brand.brandName")

    @Mapping(target = "categoryId", source = "category.categoryId")
    @Mapping(target = "categoryName", source = "category.categoryName")

    @Mapping(target = "subCategoryId", source = "subCategory.subCategoryId")
    @Mapping(target = "subCategoryName", source = "subCategory.subCategoryName")
    @Mapping(target = "referenceImages", ignore = true)
    ProductResponse toResponse(Product entity);

    @Mapping(target = "brand", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "subCategory", ignore = true)
    @Mapping(target = "referenceImageUrl", ignore = true)
    @Mapping(target = "referenceImages", ignore = true)
    void updateEntityFromRequest(
            ProductRequest request,
            @MappingTarget Product entity
    );
}
