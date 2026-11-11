package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlanogramProductReferenceTest {
    private ProductRepository products;
    private PlanogramRepository planograms;
    private PlanogramServiceImpl service;
    private Product product;
    private StoreAccessService access;
    private Store planogramStore;
    private Planogram planogram;

    @BeforeEach void setup() {
        TenantContext.setTenantId("org-a");
        planograms = mock(PlanogramRepository.class);
        PlanogramProductRepository selections = mock(PlanogramProductRepository.class);
        products = mock(ProductRepository.class);
        access = mock(StoreAccessService.class);
        when(access.currentOrganizationId()).thenReturn("org-a");
        service = PlanogramTestServices.create(planograms,
                selections,
                mock(PlanogramConfigRepository.class),
                Mappers.getMapper(PlanogramMapper.class),
                products,
                new ProductReferenceImageResponseMapper(),
                access);
        planogram = new Planogram();
        planogram.setPlanogramId("planogram");
        planogramStore = new Store();
        planogramStore.setStoreId("store");
        planogramStore.setOrgId("org-a");
        planogram.setStore(planogramStore);
        planogram.setCode("code");
        when(planograms.findByPlanogramIdAndStoreOrgId("planogram", "org-a")).thenReturn(Optional.of(planogram));
        PlanogramProduct selection = new PlanogramProduct("selection", "planogram", "product", 4, 2, 3, "A2");
        when(selections.findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc("planogram"))
                .thenReturn(List.of(selection));
        product = new Product();
        product.setProductId("product");
        product.setOrgId("org-a");
        product.setSkuCode("sku");
        product.setProductName("Product");
        when(products.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.of(product));
    }

    @AfterEach void cleanup() { TenantContext.clear(); }

    @Test void canonicalThumbnailIsExposedWithoutChangingExpectationFields() {
        product.setThumbnailUrl("https://example/primary");
        var response = service.getPlanogramById("planogram").getProducts().getFirst();
        assertEquals("selection", response.getPlanogramProductId());
        assertEquals("product", response.getProductId());
        assertEquals("sku", response.getSkuCode());
        assertNull(response.getItemCode());
        assertEquals(4, response.getExpectedQuantity());
        assertEquals(2, response.getExpectedRow());
        assertEquals(3, response.getExpectedOrder());
        assertEquals("A2", response.getExpectedPosition());
        assertEquals("https://example/primary", response.getReferenceImageUrl());
        assertNull(response.getReferenceImages().getFirst().getReferenceImageId());
        verify(products).findByProductIdAndOrgId("product", "org-a");
    }

    @Test
    void unassignedStorePlanogramIsRejected() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed"))
                .when(access).assertCanAccessStore(planogramStore);

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.getPlanogramById("planogram")).getStatusCode());
        verify(products, never()).findByProductIdAndOrgId(anyString(), anyString());
    }

    @Test
    void planogramListQueriesOnlyAccessibleStoreIds() {
        when(access.getAccessibleStoreIds()).thenReturn(List.of("store"));
        when(planograms.findAllByStoreStoreIdIn(List.of("store"))).thenReturn(List.of(planogram));

        assertEquals(1, service.getAllPlanograms().size());
        verify(planograms).findAllByStoreStoreIdIn(List.of("store"));
        verify(planograms, never()).findAllByStoreOrgId(anyString());
    }

    @Test void absentAndPresentCanonicalThumbnailsRemainReadableThroughCompatibilityFields() {
        var empty = service.getPlanogramById("planogram").getProducts().getFirst();
        assertNull(empty.getReferenceImageUrl());
        assertTrue(empty.getReferenceImages().isEmpty());
        product.setThumbnailUrl("https://example/thumbnail");
        var compatible = service.getPlanogramById("planogram").getProducts().getFirst();
        assertEquals("https://example/thumbnail", compatible.getReferenceImageUrl());
        assertEquals(1, compatible.getReferenceImages().size());
        assertEquals(4, compatible.getExpectedQuantity());
    }

    @Test void productsOutsideOrganizationRemainExcludedFromResponse() {
        when(products.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.empty());
        assertTrue(service.getPlanogramById("planogram").getProducts().isEmpty());
        verify(products, never()).findById(anyString());
        TenantContext.setTenantId("org-b");
        when(access.currentOrganizationId()).thenReturn("org-b");
        assertThrows(RuntimeException.class, () -> service.getPlanogramById("planogram"));
        verify(planograms).findByPlanogramIdAndStoreOrgId("planogram", "org-b");
    }
}
