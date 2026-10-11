package com.planogram.planogrambackend.store;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.mapper.StoreMapper;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreServiceImpl;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreServiceOwnershipTest {

    private StoreRepository stores;
    private StoreMapper mapper;
    private StoreServiceImpl service;
    private StoreAccessService access;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        stores = mock(StoreRepository.class);
        mapper = mock(StoreMapper.class);
        access = mock(StoreAccessService.class);
        service = new StoreServiceImpl(stores, mapper, access);
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void createSetsOwnershipFromTenantInsteadOfRequest() {
        StoreRequest request = new StoreRequest();
        request.setStoreCode("S-01");
        request.setStoreName("Store One");
        Store entity = new Store();
        when(mapper.toEntity(request)).thenReturn(entity);
        when(stores.save(entity)).thenReturn(entity);

        service.createStore(request);

        assertEquals("org-a", entity.getOrgId());
        assertNotNull(entity.getStoreId());
        verify(stores).existsByStoreCodeAndOrgId("S-01", "org-a");
    }

    @Test
    void readNeverFallsBackToGlobalStoreLookup() {
        Store store = new Store();
        store.setStoreId("store-a");
        store.setOrgId("org-a");
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(store));
        when(access.requireAccessibleStore("store-a", true)).thenReturn(store);

        service.getStoreById("store-a");

        verify(access).requireAccessibleStore("store-a", true);
        verify(stores, never()).findById(anyString());
    }

    @Test
    void foreignOrganizationStoreIsRejected() {
        when(access.requireAccessibleStore("store-b", true)).thenThrow(new RuntimeException("denied"));
        assertThrows(RuntimeException.class, () -> service.getStoreById("store-b"));
    }

    @Test
    void updateUsesOrganizationScopedUniqueness() {
        StoreRequest request = new StoreRequest();
        request.setStoreCode("S-02");
        Store entity = new Store();
        entity.setStoreId("store-a");
        entity.setOrgId("org-a");
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(entity));
        when(stores.save(entity)).thenReturn(entity);

        service.updateStore("store-a", request);

        verify(stores).existsByStoreCodeAndOrgIdAndStoreIdNot("S-02", "org-a", "store-a");
        verify(mapper).updateEntityFromRequest(request, entity);
    }
}
