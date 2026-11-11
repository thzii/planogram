package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.document.PlanogramLayout;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramServiceImpl;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PlanogramLifecycleServiceTest {
    private PlanogramRepository planograms;
    private PlanogramProductRepository blocks;
    private PlanogramConfigRepository configs;
    private ProductRepository products;
    private StoreAccessService access;
    private PlanogramServiceImpl service;
    private Store store;
    private Product product;
    private Planogram source;
    private PlanogramConfig config;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        planograms = mock(PlanogramRepository.class);
        blocks = mock(PlanogramProductRepository.class);
        configs = mock(PlanogramConfigRepository.class);
        products = mock(ProductRepository.class);
        access = mock(StoreAccessService.class);
        when(access.currentOrganizationId()).thenReturn("org-a");
        when(access.currentUserId()).thenReturn("admin-a");
        when(access.getAccessibleStoreIds()).thenReturn(List.of("store-a"));

        store = new Store(); store.setStoreId("store-a"); store.setOrgId("org-a"); store.setIsActive(true);
        product = new Product(); product.setProductId("product-a"); product.setOrgId("org-a"); product.setIsActive(true);
        source = planogram("planogram-a", "PG-A", "Main", PlanogramStatus.DRAFT);
        config = new PlanogramConfig(); config.setId("config-a"); config.setOrgId("org-a"); config.setPlanogramId("planogram-a");
        PlanogramLayout layout = new PlanogramLayout(); layout.setRows(2); layout.setColumns(3); config.setLayout(layout);
        config.setCompetitorProducts(List.of()); config.setKpiRules(java.util.Map.of()); config.setTargetMetrics(java.util.Map.of());

        when(planograms.findByPlanogramIdAndStoreOrgId("planogram-a", "org-a")).thenReturn(Optional.of(source));
        when(configs.findByPlanogramIdAndOrgId("planogram-a", "org-a")).thenReturn(Optional.of(config));
        when(products.findByProductIdAndOrgId("product-a", "org-a")).thenReturn(Optional.of(product));
        when(access.requireAccessibleStore("store-a", true)).thenReturn(store);
        when(planograms.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(blocks.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(configs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = PlanogramTestServices.create(planograms,
                blocks,
                configs,
                Mappers.getMapper(PlanogramMapper.class),
                products,
                new ProductReferenceImageResponseMapper(),
                access);
    }

    @AfterEach void cleanup() { TenantContext.clear(); }

    @Test
    void listCombinesStoreStatusAndSearchFiltersWithinAccessibleStores() {
        Planogram activeMatch = planogram("active", "PROMO-01", "Front Promo", PlanogramStatus.ACTIVE);
        Planogram wrongStatus = planogram("draft", "PROMO-02", "Draft Promo", PlanogramStatus.DRAFT);
        when(planograms.findAllByStoreStoreIdIn(List.of("store-a"))).thenReturn(List.of(activeMatch, wrongStatus));
        when(configs.findByPlanogramIdAndOrgId(any(), eq("org-a"))).thenReturn(Optional.empty());
        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc(any()))
                .thenReturn(List.of());

        var result = service.getPlanograms("store-a", "ACTIVE", "promo");

        assertEquals(List.of("active"), result.stream().map(value -> value.getPlanogramId()).toList());
    }

    @Test
    void inaccessibleStoreFilterIsRejectedBeforeRepositoryQuery() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.getPlanograms("store-b", null, null)).getStatusCode());
        verify(planograms, never()).findAllByStoreStoreIdIn(any());
    }

    @Test
    void duplicateCreatesDraftWithNewBlockIdsAndPreservesRepeatedSkuLayout() {
        PlanogramProduct first = block("old-1", 1, 1);
        PlanogramProduct second = block("old-2", 2, 2);
        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram-a"))
                .thenReturn(List.of(first, second), List.of());
        DuplicatePlanogramRequest request = new DuplicatePlanogramRequest(); request.setCode("PG-COPY"); request.setName("Copy");

        var response = service.duplicatePlanogram("planogram-a", request);

        assertNotEquals("planogram-a", response.getPlanogramId());
        assertEquals("DRAFT", response.getStatus());
        var captor = org.mockito.ArgumentCaptor.forClass(PlanogramProduct.class);
        verify(blocks, times(2)).save(captor.capture());
        assertEquals(List.of(1, 2), captor.getAllValues().stream().map(PlanogramProduct::getExpectedRow).toList());
        assertTrue(captor.getAllValues().stream().allMatch(value -> !value.getPlanogramProductId().startsWith("old-")));
        verify(configs).save(argThat(value -> !"config-a".equals(value.getId())
                && response.getPlanogramId().equals(value.getPlanogramId())));
    }

    @Test
    void duplicateCodeConflictDoesNotWriteAnything() {
        when(planograms.existsByStoreStoreIdAndCode("store-a", "PG-A")).thenReturn(true);
        DuplicatePlanogramRequest request = new DuplicatePlanogramRequest(); request.setCode("PG-A"); request.setName("Copy");
        ApiException error = assertThrows(ApiException.class, () -> service.duplicatePlanogram("planogram-a", request));
        assertEquals("DUPLICATE_PLANOGRAM_CODE", error.getCode());
        verify(planograms, never()).save(any());
    }

    @Test
    void validDraftCanActivateAndInactiveCanReturnToDraft() {
        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram-a"))
                .thenReturn(List.of(block("block-a", 1, 1)));
        assertEquals("ACTIVE", service.updateStatus("planogram-a", "ACTIVE").getStatus());
        source.setStatus(PlanogramStatus.INACTIVE);
        assertEquals("DRAFT", service.updateStatus("planogram-a", "DRAFT").getStatus());
    }

    @Test
    void activationRejectsEmptyLayoutAndInactiveProduct() {
        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram-a"))
                .thenReturn(List.of());
        assertEquals("INVALID_PLANOGRAM_STATUS_TRANSITION",
                assertThrows(ApiException.class, () -> service.updateStatus("planogram-a", "ACTIVE")).getCode());

        when(blocks.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram-a"))
                .thenReturn(List.of(block("block-a", 1, 1)));
        product.setIsActive(false);
        assertEquals("PRODUCT_INACTIVE",
                assertThrows(ApiException.class, () -> service.updateStatus("planogram-a", "ACTIVE")).getCode());
    }

    @Test
    void arbitraryTransitionAndActiveContentEditAreRejected() {
        assertEquals("INVALID_PLANOGRAM_STATUS_TRANSITION",
                assertThrows(ApiException.class, () -> service.updateStatus("planogram-a", "EXPIRED")).getCode());
        source.setStatus(PlanogramStatus.ACTIVE);
        com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest request =
                new com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest();
        assertEquals("INVALID_PLANOGRAM_STATUS_TRANSITION",
                assertThrows(ApiException.class, () -> service.updatePlanogram("planogram-a", request)).getCode());
    }

    @Test
    void foreignOrganizationPlanogramCannotBeDuplicatedOrTransitioned() {
        when(planograms.findByPlanogramIdAndStoreOrgId("foreign", "org-a")).thenReturn(Optional.empty());
        DuplicatePlanogramRequest request = new DuplicatePlanogramRequest(); request.setCode("COPY"); request.setName("Copy");
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.duplicatePlanogram("foreign", request)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.updateStatus("foreign", "ACTIVE")).getStatusCode());
    }

    private Planogram planogram(String id, String code, String name, PlanogramStatus status) {
        Planogram value = new Planogram(); value.setPlanogramId(id); value.setStore(store); value.setCode(code); value.setName(name);
        value.setStatus(status); value.setValidFrom(LocalDate.now().minusDays(1)); value.setValidTo(LocalDate.now().plusDays(1));
        value.setCreatedBy("admin-a"); return value;
    }

    private PlanogramProduct block(String id, int row, int order) {
        PlanogramProduct value = new PlanogramProduct(); value.setPlanogramProductId(id); value.setPlanogram(source);
        value.setProduct(product); value.setExpectedQuantity(1); value.setExpectedRow(row); value.setExpectedOrder(order);
        value.setCreatedBy("admin-a"); return value;
    }
}
