package com.planogram.planogrambackend.store.dto.request;

import lombok.Data;

@Data
public class OrganizationStoreRequest {

    private String orgId;

    private String storeId;

    private Boolean isActive;
}