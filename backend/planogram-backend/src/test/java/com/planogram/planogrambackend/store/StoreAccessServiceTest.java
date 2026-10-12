package com.planogram.planogrambackend.store;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.repository.UserStoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreAccessServiceTest {

    private UserRepository users;
    private StoreRepository stores;
    private UserStoreRepository assignments;
    private StoreAccessService access;
    private User user;
    private Store assigned;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        users = mock(UserRepository.class);
        stores = mock(StoreRepository.class);
        assignments = mock(UserStoreRepository.class);
        access = new StoreAccessService(users, stores, assignments);

        user = new User();
        user.setUserId("user-a");
        user.setUsername("account-a");
        user.setOrgId("org-a");
        user.setIsActive(true);
        assigned = store("store-a", "org-a", true);
        when(users.findByUsernameAndOrgId("account-a", "org-a")).thenReturn(Optional.of(user));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void staffCanAccessAssignedStoreAndListOnlyActiveAssignments() {
        authenticate(UserRole.FIELD_AGENT);
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(assigned));
        when(assignments.existsByIdUserIdAndIdStoreIdAndIsActiveTrue("user-a", "store-a"))
                .thenReturn(true);
        when(assignments.findActiveStoresForUserAndOrganization("user-a", "org-a"))
                .thenReturn(List.of(assigned));

        assertSame(assigned, access.requireAccessibleStore("store-a", true));
        assertEquals(List.of(assigned), access.getAccessibleActiveStores());
        assertEquals(List.of(assigned), access.getVisibleStores());
        assertEquals(List.of("store-a"), access.getAccessibleStoreIds());
        verify(stores, never()).findAllByOrgIdAndIsActiveTrue(anyString());
    }

    @Test
    void staffCannotAccessUnassignedStoreInSameOrganization() {
        authenticate(UserRole.SALES_MANAGER);
        Store unassigned = store("store-b", "org-a", true);
        when(stores.findByStoreIdAndOrgId("store-b", "org-a")).thenReturn(Optional.of(unassigned));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> access.requireAccessibleStore("store-b", true));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void staffCannotAccessStoreInAnotherOrganization() {
        authenticate(UserRole.FIELD_AGENT);
        when(stores.findByStoreIdAndOrgId("foreign-store", "org-a")).thenReturn(Optional.empty());

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> access.requireAccessibleStore("foreign-store", true)).getStatusCode());
        verify(assignments, never()).existsByIdUserIdAndIdStoreIdAndIsActiveTrue(anyString(), anyString());
    }

    @Test
    void organizationAdminCanAccessOwnStoreWithoutAssignmentAndListOrganizationStores() {
        authenticate(UserRole.ADMIN);
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(assigned));
        when(stores.findAllByOrgIdAndIsActiveTrue("org-a")).thenReturn(List.of(assigned));

        assertSame(assigned, access.requireAccessibleStore("store-a", true));
        assertEquals(List.of(assigned), access.getAccessibleActiveStores());
        verifyNoInteractions(assignments);
    }

    @Test
    void organizationAdminCanManageInactiveStoresWithoutExposingThemAsActive() {
        authenticate(UserRole.ADMIN);
        Store inactive = store("store-inactive", "org-a", false);
        when(stores.findByStoreIdAndOrgId("store-inactive", "org-a")).thenReturn(Optional.of(inactive));
        when(stores.findAllByOrgId("org-a")).thenReturn(List.of(assigned, inactive));
        when(stores.findAllByOrgIdAndIsActiveTrue("org-a")).thenReturn(List.of(assigned));

        assertSame(inactive, access.requireVisibleStore("store-inactive"));
        assertEquals(List.of(assigned, inactive), access.getVisibleStores());
        assertEquals(List.of(assigned), access.getAccessibleActiveStores());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> access.requireAccessibleStore("store-inactive", true)).getStatusCode());
    }

    @Test
    void staffCannotReadInactiveStoreEvenWhenAssignmentExists() {
        authenticate(UserRole.FIELD_AGENT);
        Store inactive = store("store-inactive", "org-a", false);
        when(stores.findByStoreIdAndOrgId("store-inactive", "org-a")).thenReturn(Optional.of(inactive));
        when(assignments.existsByIdUserIdAndIdStoreIdAndIsActiveTrue("user-a", "store-inactive"))
                .thenReturn(true);

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> access.requireVisibleStore("store-inactive")).getStatusCode());
    }

    @Test
    void organizationAdminCannotAccessAnotherOrganizationsStore() {
        authenticate(UserRole.ADMIN);
        when(stores.findByStoreIdAndOrgId("foreign-store", "org-a")).thenReturn(Optional.empty());

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> access.requireAccessibleStore("foreign-store", true)).getStatusCode());
    }

    @Test
    void aiWorkerKeepsOrganizationScopedInternalAccessWithoutUserAssignment() {
        SecurityContextHolder.getContext().setAuthentication(new AiWorkerAuthenticationToken("worker"));

        assertDoesNotThrow(() -> access.assertCanAccessStore(assigned));
        verifyNoInteractions(assignments);
        verifyNoInteractions(users);
    }

    private void authenticate(UserRole role) {
        user.setRole(role.name());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "account-a", null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    private static Store store(String id, String orgId, boolean active) {
        Store store = new Store();
        store.setStoreId(id);
        store.setOrgId(orgId);
        store.setIsActive(active);
        return store;
    }
}
