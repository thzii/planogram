package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.entity.OrganizationStore;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.mapper.StoreMapper;
import com.planogram.planogrambackend.store.repository.OrganizationStoreRepository;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final OrganizationStoreRepository organizationStoreRepository;
    private final StoreMapper storeMapper;

    @Override
    @Transactional
    public StoreResponse createStore(StoreRequest request) {

        if (request.getStoreCode() == null ||
                request.getStoreCode().isBlank()) {

            throw new RuntimeException(
                    "Store code không được để trống"
            );
        }

        if (request.getStoreName() == null ||
                request.getStoreName().isBlank()) {

            throw new RuntimeException(
                    "Store name không được để trống"
            );
        }

        if (storeRepository.existsByStoreCode(request.getStoreCode())) {

            throw new RuntimeException(
                    "Store code đã tồn tại"
            );
        }

        Store store = storeMapper.toEntity(request);

        store.setStoreId(
                java.util.UUID.randomUUID().toString()
        );

        if (store.getIsActive() == null) {
            store.setIsActive(true);
        }

        Store savedStore = storeRepository.save(store);

        return storeMapper.toResponse(savedStore);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> getAllStores() {

        return storeRepository.findAll()
                .stream()
                .map(storeMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> getMyStores() {

        String orgId = TenantContext.getTenantId();

        List<OrganizationStore> organizationStores =
                organizationStoreRepository
                        .findAllByOrgIdAndIsActiveTrue(orgId);

        return organizationStores
                .stream()
                .map(OrganizationStore::getStoreId)
                .map(storeRepository::findByStoreId)
                .filter(java.util.Optional::isPresent)
                .map(java.util.Optional::get)
                .map(storeMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public StoreResponse getStoreById(String id) {

        String orgId = TenantContext.getTenantId();

        OrganizationStore organizationStore =
                organizationStoreRepository
                        .findByOrgIdAndStoreIdAndIsActiveTrue(
                                orgId,
                                id
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Store không thuộc Organization hiện tại"
                                )
                        );

        Store store = storeRepository
                .findByStoreId(organizationStore.getStoreId())
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy Store"
                        )
                );

        return storeMapper.toResponse(store);
    }

    @Override
    @Transactional
    public StoreResponse updateStore(
            String id,
            StoreRequest request
    ) {

        Store store = storeRepository
                .findByStoreId(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy Store"
                        )
                );

        if (request.getStoreCode() != null &&
                !request.getStoreCode()
                        .equals(store.getStoreCode()) &&
                storeRepository.existsByStoreCode(
                        request.getStoreCode()
                )) {

            throw new RuntimeException(
                    "Store code đã tồn tại"
            );
        }

        storeMapper.updateEntityFromRequest(
                request,
                store
        );

        return storeMapper.toResponse(
                storeRepository.save(store)
        );
    }
}