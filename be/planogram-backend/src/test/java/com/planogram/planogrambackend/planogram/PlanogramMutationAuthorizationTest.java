package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.competitor.repository.CompetitorProductRepository;
import com.planogram.planogrambackend.competitor.repository.OrganizationCompetitorProductRepository;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramLayoutRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.*;
import com.planogram.planogrambackend.planogram.service.PlanogramServiceImpl;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlanogramMutationAuthorizationTest {
    private PlanogramRepository planograms;
    private PlanogramProductRepository selections;
    private PlanogramConfigRepository configs;
    private StoreRepository stores;
    private PlanogramServiceImpl service;
    private Planogram target;

    @BeforeEach void setup() {
        TenantContext.setTenantId("org-a");
        authenticate("ADMIN");
        planograms = mock(PlanogramRepository.class);
        selections = mock(PlanogramProductRepository.class);
        configs = mock(PlanogramConfigRepository.class);
        stores = mock(StoreRepository.class);
        UserRepository users = mock(UserRepository.class);
        User user = new User();
        user.setUserId("fixture-user");
        user.setIsActive(true);
        when(users.findByUsernameAndOrgId("fixture-account", "org-a")).thenReturn(Optional.of(user));
        service = new PlanogramServiceImpl(planograms, selections, configs, Mappers.getMapper(PlanogramMapper.class),
                mock(ProductRepository.class), new ProductReferenceImageResponseMapper(),
                mock(CompetitorProductRepository.class), mock(OrganizationCompetitorProductRepository.class),
                users, stores);
        target = new Planogram();
        target.setPlanogramId("planogram-a");
        target.setOrgId("org-a");
        target.setStoreId("store-a");
        when(planograms.findByPlanogramIdAndOrgId("planogram-a", "org-a")).thenReturn(Optional.of(target));
        when(planograms.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(configs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Store store = new Store();
        store.setStoreId("store-a");
        store.setOrgId("org-a");
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(store));
    }

    @AfterEach void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "fixture-account", null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private PlanogramRequest request() {
        PlanogramRequest request = new PlanogramRequest();
        request.setStoreId("store-a");
        request.setCode("fixture-code");
        request.setName("Fixture Planogram");
        request.setStatus("DRAFT");
        PlanogramLayoutRequest layout = new PlanogramLayoutRequest();
        layout.setRows(1);
        layout.setColumns(1);
        request.setLayout(layout);
        request.setProducts(List.of());
        request.setCompetitorProducts(List.of());
        return request;
    }

    private void deniedBoth(HttpStatus status) {
        assertEquals(status, assertThrows(ResponseStatusException.class,
                () -> service.createPlanogram(request())).getStatusCode());
        assertEquals(status, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-a", request())).getStatusCode());
        verify(planograms, never()).save(any());
        verify(selections, never()).deleteAllByPlanogramId(anyString());
        verify(configs, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYSTEM_ADMIN", "FIELD_AGENT", "SALES_MANAGER", "TRIAL_USER"})
    void nonAdminsCannotBypassHttpSecurityThroughService(String role) {
        authenticate(role);
        deniedBoth(HttpStatus.FORBIDDEN);
        verifyNoInteractions(stores);
    }

    @Test void unauthenticatedServiceCallsAreDenied() {
        SecurityContextHolder.clearContext();
        deniedBoth(HttpStatus.UNAUTHORIZED);
    }

    @Test void missingAuthenticatedOrganizationIsDenied() {
        TenantContext.clear();
        deniedBoth(HttpStatus.UNAUTHORIZED);
    }

    @Test void storeOutsideOrganizationIsDenied() {
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.empty());
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @Test void inactiveStoreIsDenied() {
        Store store = new Store();
        store.setIsActive(false);
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.of(store));
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @Test void missingStoreIsDenied() {
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.empty());
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @Test void anotherOrganizationsPlanogramCannotBeUpdated() {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-b", request())).getStatusCode());
        verify(planograms).findByPlanogramIdAndOrgId("planogram-b", "org-a");
        verify(planograms, never()).findById(anyString());
        verify(planograms, never()).save(any());
        verifyNoInteractions(stores, selections, configs);
    }

    @Test void updateCannotMoveToAnUnassignedStore() {
        PlanogramRequest request = request();
        request.setStoreId("unassigned-store");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-a", request)).getStatusCode());
        assertEquals("store-a", target.getStoreId());
        verify(planograms, never()).save(any());
    }

    @Test void reassignmentCannotBypassChangedOriginalStoreOwnership() {
        when(stores.findByStoreIdAndOrgId("store-a", "org-a")).thenReturn(Optional.empty());
        PlanogramRequest request = request();
        request.setStoreId("different-store");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-a", request)).getStatusCode());
        verify(planograms, never()).save(any());
        verify(stores, never()).findByStoreIdAndOrgId("different-store", "org-a");
    }

    @Test void validAdminCreationUsesAuthenticatedOrganization() {
        var response = service.createPlanogram(request());
        assertNotNull(response.getPlanogramId());
        verify(planograms).save(argThat(value -> "org-a".equals(value.getOrgId())
                && "store-a".equals(value.getStoreId()) && "fixture-user".equals(value.getCreatedBy())));
        verify(configs).save(argThat(value -> "org-a".equals(value.getOrgId())));
    }

    @Test void validAdminUpdatePreservesTenantAndPersistsResult() {
        assertEquals("planogram-a", service.updatePlanogram("planogram-a", request()).getPlanogramId());
        assertEquals("org-a", target.getOrgId());
        verify(planograms).save(target);
        verify(selections).deleteAllByPlanogramId("planogram-a");
        verify(configs).save(argThat(value -> "org-a".equals(value.getOrgId())));
    }
}
