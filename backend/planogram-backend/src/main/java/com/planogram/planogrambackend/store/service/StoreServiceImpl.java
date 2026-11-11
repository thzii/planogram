package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.mapper.StoreMapper;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.repository.StoreSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final StoreMapper storeMapper;
    private final StoreAccessService storeAccessService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<StoreResponse> getStoresPage(StatusPageQuery query) {
        query.validate();
        String orgId = storeAccessService.currentOrganizationId();
        List<String> allowedStores = storeAccessService.hasOrganizationWideAccess()
                ? null : storeAccessService.getAccessibleStoreIds();
        return PageResponse.from(storeRepository.findAll(
                StoreSpecifications.matching(query, orgId, allowedStores),
                query.toPageable("storeId", "storeName")).map(storeMapper::toResponse));
    }

    @Override
    @Transactional
    public StoreResponse createStore(StoreRequest request) {
        String orgId = requireOrganization();
        normalize(request);
        requireStoreName(request);
        if (request.getStoreCode() != null
                && storeRepository.existsByStoreCodeAndOrgId(request.getStoreCode(), orgId)) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_STORE_CODE",
                    "Store code already exists in this organization");
        }

        Store store = storeMapper.toEntity(request);
        store.setStoreId(java.util.UUID.randomUUID().toString());
        store.setOrgId(orgId);
        store.setCreatedBy(storeAccessService.currentUserId());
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
        return storeAccessService.getVisibleStores().stream()
                .map(storeMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StoreResponse getStoreById(String id) {
        Store store = storeAccessService.requireVisibleStore(id);
        return storeMapper.toResponse(store);
    }

    @Override
    @Transactional
    public StoreResponse updateStore(String id, StoreRequest request) {
        String orgId = requireOrganization();
        normalize(request);
        requireStoreName(request);
        Store store = storeRepository.findByStoreIdAndOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Store not found in current organization"));

        if (request.getStoreCode() != null
                && storeRepository.existsByStoreCodeAndOrgIdAndStoreIdNot(
                        request.getStoreCode(), orgId, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_STORE_CODE",
                    "Store code already exists in this organization");
        }

        Boolean previousActive = store.getIsActive();
        storeMapper.updateEntityFromRequest(request, store);
        if (store.getIsActive() == null) {
            store.setIsActive(previousActive);
        }
        store.setUpdatedBy(storeAccessService.currentUserId());
        return storeMapper.toResponse(storeRepository.save(store));
    }

    private String requireOrganization() {
        String orgId = TenantContext.getTenantId();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Organization context is required");
        }
        return orgId;
    }

    private void requireStoreName(StoreRequest request) {
        if (request == null || request.getStoreName() == null || request.getStoreName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store name is required");
        }
    }

    private void normalize(StoreRequest request) {
        if (request == null) {
            return;
        }
        request.setStoreCode(trimToNull(request.getStoreCode()));
        request.setStoreName(trimToNull(request.getStoreName()));
        request.setAddress(trimToNull(request.getAddress()));
        request.setRegion(trimToNull(request.getRegion()));
        request.setOwnerName(trimToNull(request.getOwnerName()));
        request.setOwnerPhone(trimToNull(request.getOwnerPhone()));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
