package com.planogram.planogrambackend.store.mapper;

import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.entity.Store;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface StoreMapper {

    @Mapping(target = "storeId", ignore = true)
    @Mapping(target = "orgId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    Store toEntity(StoreRequest request);

    @Mapping(target = "storeType", ignore = true)
    StoreResponse toResponse(Store entity);

    @Mapping(target = "storeId", ignore = true)
    @Mapping(target = "orgId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    void updateEntityFromRequest(
            StoreRequest request,
            @MappingTarget Store entity
    );
}
