package com.planogram.planogrambackend.store;

import com.planogram.planogrambackend.common.error.ApiException;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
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
        when(access.currentUserId()).thenReturn("admin-a");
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
        assertEquals("admin-a", entity.getCreatedBy());
        assertNotNull(entity.getStoreId());
        verify(stores).existsByStoreCodeAndOrgId("S-01", "org-a");
    }

    @Test
    void readNeverFallsBackToGlobalStoreLookup() {
        Store store = new Store();
        store.setStoreId("store-a");
        store.setOrgId("org-a");
        when(access.requireVisibleStore("store-a")).thenReturn(store);

        service.getStoreById("store-a");

        verify(access).requireVisibleStore("store-a");
        verify(stores, never()).findById(anyString());
    }

    @Test
    void foreignOrganizationStoreIsRejected() {
        when(access.requireVisibleStore("store-b")).thenThrow(new RuntimeException("denied"));
        assertThrows(RuntimeException.class, () -> service.getStoreById("store-b"));
    }

    @Test
    void updateUsesOrganizationScopedUniqueness() {
        StoreRequest request = new StoreRequest();
        request.setStoreCode("S-02");
        request.setStoreName("Store Two");
        Store entity = new Store();
        entity.setStoreId("store-a");
        entity.setOrgId("org-a");
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(entity));
        when(stores.save(entity)).thenReturn(entity);

        service.updateStore("store-a", request);

        verify(stores).existsByStoreCodeAndOrgIdAndStoreIdNot("S-02", "org-a", "store-a");
        verify(mapper).updateEntityFromRequest(request, entity);
        assertEquals("admin-a", entity.getUpdatedBy());
    }

    @Test
    void managementListUsesRoleAwareVisibilityInsteadOfActiveOnlyList() {
        Store active = new Store();
        Store inactive = new Store();
        when(access.getVisibleStores()).thenReturn(List.of(active, inactive));

        assertEquals(2, service.getMyStores().size());

        verify(access).getVisibleStores();
        verify(access, never()).getAccessibleActiveStores();
    }

    @Test
    void duplicateCodeWithinOrganizationReturnsConflict() {
        StoreRequest request = new StoreRequest();
        request.setStoreCode(" S-01 ");
        request.setStoreName("Store One");
        when(stores.existsByStoreCodeAndOrgId("S-01", "org-a")).thenReturn(true);

        ApiException error = assertThrows(ApiException.class,
                () -> service.createStore(request));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("DUPLICATE_STORE_CODE", error.getCode());
        verify(stores, never()).save(any());
    }

    @Test
    void blankStoreNameIsRejected() {
        StoreRequest request = new StoreRequest();
        request.setStoreName("  ");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.createStore(request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void updateCannotCrossOrganizationBoundary() {
        StoreRequest request = new StoreRequest();
        request.setStoreName("Foreign Store");
        when(stores.findByStoreIdAndOrgId("store-b", "org-a")).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateStore("store-b", request));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(stores, never()).save(any());
    }
}
