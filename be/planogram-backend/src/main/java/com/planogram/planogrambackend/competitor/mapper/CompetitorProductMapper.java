package com.planogram.planogrambackend.competitor.mapper;

import com.planogram.planogrambackend.competitor.dto.request.CompetitorProductRequest;
import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;
import com.planogram.planogrambackend.competitor.entity.CompetitorProduct;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface CompetitorProductMapper {

    CompetitorProduct toEntity(
            CompetitorProductRequest request
    );

    @Mapping(
            target = "assignedToOrganization",
            ignore = true
    )
    CompetitorProductResponse toResponse(
            CompetitorProduct entity
    );

    void updateEntityFromRequest(
            CompetitorProductRequest request,
            @MappingTarget CompetitorProduct entity
    );
}