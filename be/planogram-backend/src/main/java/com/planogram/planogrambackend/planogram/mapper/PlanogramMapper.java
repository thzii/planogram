package com.planogram.planogrambackend.planogram.mapper;

import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface PlanogramMapper {

    Planogram toEntity(PlanogramRequest request);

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

        response.setBrandId(
                sqlEntity.getBrandId()
        );

        response.setCode(
                sqlEntity.getCode()
        );

        response.setName(
                sqlEntity.getName()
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
                sqlEntity.getStatus()
        );

        response.setCreatedBy(
                sqlEntity.getCreatedBy()
        );

        return response;
    }
}