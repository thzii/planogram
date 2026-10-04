package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.store.dto.request.OrganizationStoreRequest;
import com.planogram.planogrambackend.store.dto.response.OrganizationStoreResponse;

import java.util.List;

public interface OrganizationStoreService {

    OrganizationStoreResponse assignStoreToOrganization(
            OrganizationStoreRequest request
    );

    List<OrganizationStoreResponse> getOrganizationStores(
            String orgId
    );

    OrganizationStoreResponse getOrganizationStore(
            String orgId,
            String storeId
    );

    void removeStoreFromOrganization(
            String orgId,
            String storeId
    );
}