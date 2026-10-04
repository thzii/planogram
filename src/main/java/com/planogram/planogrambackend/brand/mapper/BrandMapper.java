package com.planogram.planogrambackend.brand.mapper;

import com.planogram.planogrambackend.brand.dto.request.BrandRequest;
import com.planogram.planogrambackend.brand.dto.response.BrandResponse;
import com.planogram.planogrambackend.brand.entity.Brand;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface BrandMapper {

    Brand toEntity(BrandRequest request);

    BrandResponse toResponse(Brand entity);

    void updateEntityFromRequest(
            BrandRequest request,
            @MappingTarget Brand entity
    );
}