package com.planogram.planogrambackend.store.mapper;

import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.entity.Store;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface StoreMapper {

    Store toEntity(StoreRequest request);

    StoreResponse toResponse(Store entity);

    void updateEntityFromRequest(
            StoreRequest request,
            @MappingTarget Store entity
    );
}