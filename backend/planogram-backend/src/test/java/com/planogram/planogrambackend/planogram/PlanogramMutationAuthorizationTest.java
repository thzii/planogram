package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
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
import com.planogram.planogrambackend.store.service.StoreAccessService;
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
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlanogramMutationAuthorizationTest {
    private PlanogramRepository planograms;
    private PlanogramProductRepository selections;
    private PlanogramConfigRepository configs;
    private StoreAccessService access;
    private PlanogramServiceImpl service;
    private Planogram target;

    @BeforeEach void setup() {
        TenantContext.setTenantId("org-a");
        authenticate("ADMIN");
        planograms = mock(PlanogramRepository.class);
        selections = mock(PlanogramProductRepository.class);
        configs = mock(PlanogramConfigRepository.class);
        access = mock(StoreAccessService.class);
        when(access.currentOrganizationId()).thenReturn("org-a");
        when(access.currentUserId()).thenReturn("fixture-user");
        service = PlanogramTestServices.create(planograms,
                selections,
                configs,
                Mappers.getMapper(PlanogramMapper.class),
                mock(ProductRepository.class),
                new ProductReferenceImageResponseMapper(),
                access);
        target = new Planogram();
        target.setPlanogramId("planogram-a");
        Store store = new Store();
        store.setStoreId("store-a");
        store.setOrgId("org-a");
        target.setStore(store);
        when(planograms.findByPlanogramIdAndStoreOrgId("planogram-a", "org-a")).thenReturn(Optional.of(target));
        when(planograms.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(configs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(access.requireAccessibleStore("store-a", true)).thenReturn(store);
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
        request.setValidFrom(LocalDate.of(2026, 1, 1));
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
        verify(selections, never()).deleteAllByPlanogramPlanogramId(anyString());
        verify(configs, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYSTEM_ADMIN"})
    void unsupportedMutationRolesCannotBypassService(String role) {
        authenticate(role);
        when(access.currentOrganizationId()).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"));
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"FIELD_AGENT", "SALES_MANAGER"})
    void assignedStaffCanCreatePlanogram(String role) {
        authenticate(role);
        assertNotNull(service.createPlanogram(request()).getPlanogramId());
        verify(access).requireAccessibleStore("store-a", true);
    }

    @Test void unauthenticatedServiceCallsAreDenied() {
        SecurityContextHolder.clearContext();
        when(access.currentOrganizationId()).thenThrow(
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
        deniedBoth(HttpStatus.UNAUTHORIZED);
    }

    @Test void missingAuthenticatedOrganizationIsDenied() {
        TenantContext.clear();
        when(access.currentOrganizationId()).thenThrow(
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated organization is required"));
        deniedBoth(HttpStatus.UNAUTHORIZED);
    }

    @Test void storeOutsideOrganizationIsDenied() {
        when(access.requireAccessibleStore("store-a", true)).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"));
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @Test void inactiveStoreIsDenied() {
        when(access.requireAccessibleStore("store-a", true)).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"));
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @Test void missingStoreIsDenied() {
        when(access.requireAccessibleStore("store-a", true)).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"));
        deniedBoth(HttpStatus.FORBIDDEN);
    }

    @Test void anotherOrganizationsPlanogramCannotBeUpdated() {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-b", request())).getStatusCode());
        verify(planograms).findByPlanogramIdAndStoreOrgId("planogram-b", "org-a");
        verify(planograms, never()).findById(anyString());
        verify(planograms, never()).save(any());
        verifyNoInteractions(selections, configs);
    }

    @Test void updateCannotMoveToAnUnassignedStore() {
        PlanogramRequest request = request();
        request.setStoreId("unassigned-store");
        when(access.requireAccessibleStore("unassigned-store", true)).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-a", request)).getStatusCode());
        assertEquals("store-a", target.getStoreId());
        verify(planograms, never()).save(any());
    }

    @Test void reassignmentCannotBypassChangedOriginalStoreOwnership() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"))
                .when(access).assertCanAccessStore(target.getStore());
        PlanogramRequest request = request();
        request.setStoreId("different-store");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.updatePlanogram("planogram-a", request)).getStatusCode());
        verify(planograms, never()).save(any());
        verify(access, never()).requireAccessibleStore("different-store", true);
    }

    @Test void validAdminCreationUsesAuthenticatedOrganization() {
        var response = service.createPlanogram(request());
        assertNotNull(response.getPlanogramId());
        verify(planograms).save(argThat(value -> "org-a".equals(value.getStore().getOrgId())
                && "store-a".equals(value.getStoreId()) && "fixture-user".equals(value.getCreatedBy())));
        verify(configs).save(argThat(value -> "org-a".equals(value.getOrgId())));
    }

    @Test void validAdminUpdatePreservesTenantAndPersistsResult() {
        assertEquals("planogram-a", service.updatePlanogram("planogram-a", request()).getPlanogramId());
        assertEquals("org-a", target.getStore().getOrgId());
        verify(planograms).save(target);
        verify(selections).deleteAllByPlanogramPlanogramId("planogram-a");
        verify(configs).save(argThat(value -> "org-a".equals(value.getOrgId())));
    }
}
