package com.planogram.planogrambackend.planogram.mapper;

import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface PlanogramMapper {

    @Mapping(target = "planogramId", ignore = true)
    @Mapping(target = "store", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    Planogram toEntity(PlanogramRequest request);

    @Mapping(target = "planogramId", ignore = true)
    @Mapping(target = "store", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    void updateEntityFromRequest(
            PlanogramRequest request,
            @MappingTarget Planogram entity
    );

    default PlanogramResponse toResponse(
            Planogram sqlEntity,
            PlanogramConfig mongoDoc
    ) {

        if (sqlEntity == null) {
            return null;
        }

        PlanogramResponse response =
                new PlanogramResponse();

        response.setPlanogramId(
                sqlEntity.getPlanogramId()
        );

        response.setStoreId(
                sqlEntity.getStoreId()
        );

        response.setCode(
                sqlEntity.getCode()
        );

        response.setName(
                sqlEntity.getName()
        );

        response.setDescription(
                sqlEntity.getDescription()
        );

        response.setZoneCode(
                sqlEntity.getZoneCode()
        );

        response.setZoneName(
                sqlEntity.getZoneName()
        );

        response.setValidFrom(
                sqlEntity.getValidFrom()
        );

        response.setValidTo(
                sqlEntity.getValidTo()
        );

        response.setStatus(
                sqlEntity.getStatus() != null ? sqlEntity.getStatus().name() : null
        );

        response.setCreatedBy(
                sqlEntity.getCreatedBy()
        );

        response.setCreatedAt(sqlEntity.getCreatedAt());
        response.setUpdatedBy(sqlEntity.getUpdatedBy());
        response.setUpdatedAt(sqlEntity.getUpdatedAt());

        return response;
    }
}
