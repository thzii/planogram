package com.planogram.planogrambackend.store;

import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.mapper.StoreMapper;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import com.planogram.planogrambackend.store.service.StoreServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
@Import(StoreServiceImpl.class)
class StorePaginationTest {
    @Autowired EntityManager entities;
    @Autowired StoreServiceImpl service;
    @MockitoBean StoreAccessService access;
    @MockitoBean StoreMapper mapper;

    @BeforeEach
    void setup() {
        when(access.currentOrganizationId()).thenReturn("org-a");
        when(mapper.toResponse(any(Store.class))).thenAnswer(call -> {
            StoreResponse response = new StoreResponse();
            response.setStoreId(((Store) call.getArgument(0)).getStoreId());
            return response;
        });
        persist("assigned", "org-a", true);
        persist("unassigned", "org-a", true);
        persist("inactive", "org-a", false);
        persist("foreign", "org-b", true);
        entities.flush();
    }

    private void persist(String id, String org, boolean active) {
        Store store = new Store();
        store.setStoreId(id); store.setOrgId(org); store.setStoreName(id); store.setStoreCode(id);
        store.setIsActive(active); entities.persist(store);
    }

    @Test
    void unassignedAgentCannotReadStores() {
        when(access.getAccessibleStoreIds()).thenReturn(List.of());
        assertThat(service.getStoresPage(new StatusPageQuery()).totalElements()).isZero();
        verifyNoInteractions(mapper);
    }

    @Test
    void assignedIdsCannotBypassTenantBoundary() {
        when(access.getAccessibleStoreIds()).thenReturn(List.of("assigned", "foreign"));
        assertThat(service.getStoresPage(new StatusPageQuery()).content())
                .extracting(StoreResponse::getStoreId).containsExactly("assigned");
    }

    @Test
    void adminCanManageInactiveStoresWithinOrganization() {
        when(access.hasOrganizationWideAccess()).thenReturn(true);
        assertThat(service.getStoresPage(new StatusPageQuery()).totalElements()).isEqualTo(3);
        StatusPageQuery query = new StatusPageQuery(); query.setStatus("INACTIVE");
        assertThat(service.getStoresPage(query).content()).extracting(StoreResponse::getStoreId).containsExactly("inactive");
        verify(access, never()).getAccessibleStoreIds();
    }
}
