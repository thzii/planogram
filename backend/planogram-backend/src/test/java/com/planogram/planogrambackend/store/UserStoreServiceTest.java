package com.planogram.planogrambackend.store;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.repository.UserStoreRepository;
import com.planogram.planogrambackend.store.service.UserStoreServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserStoreServiceTest {

    private UserStoreRepository assignments;
    private UserRepository users;
    private StoreRepository stores;
    private UserStoreServiceImpl service;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        assignments = mock(UserStoreRepository.class);
        users = mock(UserRepository.class);
        stores = mock(StoreRepository.class);
        service = new UserStoreServiceImpl(assignments, users, stores);
        when(assignments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void assignsUserToMultipleStoresWithinOrganization() {
        User user = user("user-a", "org-a");
        User admin = user("admin-a", "org-a");
        Store first = store("store-a", "org-a");
        Store second = store("store-b", "org-a");
        when(users.findByUserIdAndOrgId("user-a", "org-a")).thenReturn(Optional.of(user));
        when(users.findByUserIdAndOrgId("admin-a", "org-a")).thenReturn(Optional.of(admin));
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(first));
        when(stores.findByStoreIdAndOrgId("store-b", "org-a")).thenReturn(Optional.of(second));

        UserStore firstAssignment = service.assignUserToStore("user-a", "store-a", "admin-a");
        UserStore secondAssignment = service.assignUserToStore("user-a", "store-b", "admin-a");

        assertEquals("user-a", firstAssignment.getId().getUserId());
        assertEquals("store-a", firstAssignment.getId().getStoreId());
        assertEquals("store-b", secondAssignment.getId().getStoreId());
        assertSame(user, firstAssignment.getUser());
        assertSame(first, firstAssignment.getStore());
        assertTrue(firstAssignment.getIsActive());
        verify(assignments, times(2)).save(any(UserStore.class));
    }

    @Test
    void rejectsUserFromAnotherOrganization() {
        when(users.findByUserIdAndOrgId("foreign-user", "org-a")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.assignUserToStore("foreign-user", "store-a", "admin-a"));

        verifyNoInteractions(stores, assignments);
    }

    @Test
    void rejectsStoreFromAnotherOrganization() {
        when(users.findByUserIdAndOrgId("user-a", "org-a"))
                .thenReturn(Optional.of(user("user-a", "org-a")));
        when(stores.findByStoreIdAndOrgId("foreign-store", "org-a")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.assignUserToStore("user-a", "foreign-store", "admin-a"));

        verify(assignments, never()).save(any());
    }

    @Test
    void rejectsAssignerFromAnotherOrganization() {
        when(users.findByUserIdAndOrgId("user-a", "org-a"))
                .thenReturn(Optional.of(user("user-a", "org-a")));
        when(stores.findByStoreIdAndOrgId("store-a", "org-a"))
                .thenReturn(Optional.of(store("store-a", "org-a")));
        when(users.findByUserIdAndOrgId("foreign-admin", "org-a")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.assignUserToStore("user-a", "store-a", "foreign-admin"));

        verify(assignments, never()).save(any());
    }

    @Test
    void activeStoreLookupIsScopedByUserAndOrganization() {
        User user = user("user-a", "org-a");
        List<Store> expected = List.of(store("store-a", "org-a"), store("store-b", "org-a"));
        when(users.findByUserIdAndOrgId("user-a", "org-a")).thenReturn(Optional.of(user));
        when(assignments.findActiveStoresForUserAndOrganization("user-a", "org-a")).thenReturn(expected);

        assertEquals(expected, service.getActiveStoresForUser("user-a"));
    }

    @Test
    void duplicateActiveAssignmentIsRejected() {
        User user = user("user-a", "org-a");
        User admin = user("admin-a", "org-a");
        Store store = store("store-a", "org-a");
        UserStore existing = new UserStore();
        existing.setIsActive(true);
        when(users.findByUserIdAndOrgId("user-a", "org-a")).thenReturn(Optional.of(user));
        when(users.findByUserIdAndOrgId("admin-a", "org-a")).thenReturn(Optional.of(admin));
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(store));
        when(assignments.findByIdUserIdAndIdStoreId("user-a", "store-a"))
                .thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class,
                () -> service.assignUserToStore("user-a", "store-a", "admin-a"));
        verify(assignments, never()).save(any());
    }

    @Test
    void inactiveUserOrStoreCannotBeAssigned() {
        User inactive = user("user-a", "org-a");
        inactive.setIsActive(false);
        when(users.findByUserIdAndOrgId("user-a", "org-a")).thenReturn(Optional.of(inactive));
        assertThrows(IllegalArgumentException.class,
                () -> service.assignUserToStore("user-a", "store-a", "admin-a"));

        User active = user("user-a", "org-a");
        when(users.findByUserIdAndOrgId("user-a", "org-a")).thenReturn(Optional.of(active));
        Store inactiveStore = store("store-a", "org-a");
        inactiveStore.setIsActive(false);
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(inactiveStore));
        assertThrows(IllegalArgumentException.class,
                () -> service.assignUserToStore("user-a", "store-a", "admin-a"));
        verify(assignments, never()).save(any());
    }

    @Test
    void removingAssignmentIsTenantScopedAndSoftDeletesIt() {
        UserStore assignment = new UserStore();
        assignment.setIsActive(true);
        when(users.findByUserIdAndOrgId("user-a", "org-a"))
                .thenReturn(Optional.of(user("user-a", "org-a")));
        when(stores.findByStoreIdAndOrgId("store-a", "org-a"))
                .thenReturn(Optional.of(store("store-a", "org-a")));
        when(assignments.findByIdUserIdAndIdStoreId("user-a", "store-a"))
                .thenReturn(Optional.of(assignment));

        service.removeUserFromStore("user-a", "store-a");

        assertFalse(assignment.getIsActive());
        verify(assignments).save(assignment);
    }

    private static User user(String id, String orgId) {
        User user = new User();
        user.setUserId(id);
        user.setOrgId(orgId);
        user.setIsActive(true);
        return user;
    }

    private static Store store(String id, String orgId) {
        Store store = new Store();
        store.setStoreId(id);
        store.setOrgId(orgId);
        store.setIsActive(true);
        return store;
    }
}
