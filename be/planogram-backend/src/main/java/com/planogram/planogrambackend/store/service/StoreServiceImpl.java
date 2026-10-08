package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.mapper.StoreMapper;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final StoreMapper storeMapper;

    @Override
    @Transactional
    public StoreResponse createStore(StoreRequest request) {
        String orgId = requireOrganization();
        if (request.getStoreName() == null || request.getStoreName().isBlank()) {
            throw new RuntimeException("Store name is required");
        }
        if (request.getStoreCode() != null && !request.getStoreCode().isBlank()
                && storeRepository.existsByStoreCodeAndOrgId(request.getStoreCode(), orgId)) {
            throw new RuntimeException("Store code already exists in this organization");
        }

        Store store = storeMapper.toEntity(request);
        store.setStoreId(java.util.UUID.randomUUID().toString());
        store.setOrgId(orgId);
        if (store.getIsActive() == null) {
            store.setIsActive(true);
        }
        return storeMapper.toResponse(storeRepository.save(store));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> getAllStores() {
        return storeRepository.findAll().stream().map(storeMapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> getMyStores() {
        return storeRepository.findAllByOrgIdAndIsActiveTrue(requireOrganization()).stream()
                .map(storeMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StoreResponse getStoreById(String id) {
        Store store = storeRepository.findByStoreIdAndOrgId(id, requireOrganization())
                .filter(candidate -> Boolean.TRUE.equals(candidate.getIsActive()))
                .orElseThrow(() -> new RuntimeException("Store not found in current organization"));
        return storeMapper.toResponse(store);
    }

    @Override
    @Transactional
    public StoreResponse updateStore(String id, StoreRequest request) {
        String orgId = requireOrganization();
        Store store = storeRepository.findByStoreIdAndOrgId(id, orgId)
                .orElseThrow(() -> new RuntimeException("Store not found in current organization"));

        if (request.getStoreCode() != null && !request.getStoreCode().isBlank()
                && storeRepository.existsByStoreCodeAndOrgIdAndStoreIdNot(
                        request.getStoreCode(), orgId, id)) {
            throw new RuntimeException("Store code already exists in this organization");
        }

        storeMapper.updateEntityFromRequest(request, store);
        return storeMapper.toResponse(storeRepository.save(store));
    }

    private String requireOrganization() {
        String orgId = TenantContext.getTenantId();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new RuntimeException("Organization context is required");
        }
        return orgId;
    }
}
