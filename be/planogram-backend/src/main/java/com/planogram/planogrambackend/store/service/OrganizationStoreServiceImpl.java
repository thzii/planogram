package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.store.dto.request.OrganizationStoreRequest;
import com.planogram.planogrambackend.store.dto.response.OrganizationStoreResponse;
import com.planogram.planogrambackend.store.entity.OrganizationStore;
import com.planogram.planogrambackend.store.entity.OrganizationStoreId;
import com.planogram.planogrambackend.store.repository.OrganizationStoreRepository;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrganizationStoreServiceImpl
        implements OrganizationStoreService {

    private final OrganizationStoreRepository organizationStoreRepository;
    private final StoreRepository storeRepository;

    @Override
    @Transactional
    public OrganizationStoreResponse assignStoreToOrganization(
            OrganizationStoreRequest request
    ) {

        if (request.getOrgId() == null ||
                request.getOrgId().isBlank()) {

            throw new RuntimeException(
                    "OrgID không được để trống"
            );
        }

        if (request.getStoreId() == null ||
                request.getStoreId().isBlank()) {

            throw new RuntimeException(
                    "StoreID không được để trống"
            );
        }

        storeRepository.findByStoreId(request.getStoreId())
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy Store"
                        )
                );

        if (organizationStoreRepository
                .existsByOrgIdAndStoreId(
                        request.getOrgId(),
                        request.getStoreId()
                )) {

            throw new RuntimeException(
                    "Store đã được assign cho Organization"
            );
        }

        OrganizationStore organizationStore =
                new OrganizationStore();

        organizationStore.setOrgId(
                request.getOrgId()
        );

        organizationStore.setStoreId(
                request.getStoreId()
        );

        organizationStore.setIsActive(
                request.getIsActive() == null
                        ? true
                        : request.getIsActive()
        );

        organizationStore.setCreatedAt(
                LocalDateTime.now()
        );

        organizationStore.setUpdatedAt(
                LocalDateTime.now()
        );

        OrganizationStore saved =
                organizationStoreRepository.save(
                        organizationStore
                );

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrganizationStoreResponse> getOrganizationStores(
            String orgId
    ) {

        return organizationStoreRepository
                .findAllByOrgId(orgId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationStoreResponse getOrganizationStore(
            String orgId,
            String storeId
    ) {

        OrganizationStore organizationStore =
                organizationStoreRepository
                        .findByOrgIdAndStoreId(
                                orgId,
                                storeId
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Organization Store không tồn tại"
                                )
                        );

        return toResponse(organizationStore);
    }

    @Override
    @Transactional
    public void removeStoreFromOrganization(
            String orgId,
            String storeId
    ) {

        OrganizationStore organizationStore =
                organizationStoreRepository
                        .findByOrgIdAndStoreId(
                                orgId,
                                storeId
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Organization Store không tồn tại"
                                )
                        );

        organizationStoreRepository.delete(
                organizationStore
        );
    }

    private OrganizationStoreResponse toResponse(
            OrganizationStore entity
    ) {

        OrganizationStoreResponse response =
                new OrganizationStoreResponse();

        response.setOrgId(entity.getOrgId());
        response.setStoreId(entity.getStoreId());
        response.setIsActive(entity.getIsActive());
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());

        return response;
    }
}