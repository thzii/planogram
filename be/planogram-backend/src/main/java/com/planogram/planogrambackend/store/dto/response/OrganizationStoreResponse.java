package com.planogram.planogrambackend.store.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OrganizationStoreResponse {

    private String orgId;

    private String storeId;

    private Boolean isActive;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}