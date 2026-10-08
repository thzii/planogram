package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.competitor.repository.CompetitorProductRepository;
import com.planogram.planogrambackend.competitor.repository.OrganizationCompetitorProductRepository;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramServiceImpl;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductReferenceImage;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.repository.OrganizationStoreRepository;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlanogramProductReferenceTest {
    private ProductRepository products;
    private PlanogramRepository planograms;
    private PlanogramServiceImpl service;
    private Product product;

    @BeforeEach void setup() {
        TenantContext.setTenantId("org-a");
        planograms = mock(PlanogramRepository.class);
        PlanogramProductRepository selections = mock(PlanogramProductRepository.class);
        products = mock(ProductRepository.class);
        service = new PlanogramServiceImpl(planograms, selections, mock(PlanogramConfigRepository.class),
                Mappers.getMapper(PlanogramMapper.class), products, new ProductReferenceImageResponseMapper(),
                mock(CompetitorProductRepository.class), mock(OrganizationCompetitorProductRepository.class),
                mock(UserRepository.class), mock(OrganizationStoreRepository.class), mock(StoreRepository.class));
        Planogram planogram = new Planogram();
        planogram.setPlanogramId("planogram");
        planogram.setOrgId("org-a");
        planogram.setCode("code");
        when(planograms.findByPlanogramIdAndOrgId("planogram", "org-a")).thenReturn(Optional.of(planogram));
        PlanogramProduct selection = new PlanogramProduct("selection", "planogram", "product", 4, 2, 3, "A2");
        when(selections.findAllByPlanogramId("planogram")).thenReturn(List.of(selection));
        product = new Product();
        product.setProductId("product");
        product.setOrgId("org-a");
        product.setSkuCode("sku");
        product.setItemCode("item");
        product.setProductName("Product");
        when(products.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.of(product));
    }

    @AfterEach void cleanup() { TenantContext.clear(); }

    @Test void multiReferencesAreAddedWithoutChangingProductOrExpectationFields() {
        product.setReferenceImageUrl("https://example/primary");
        ProductReferenceImage image = new ProductReferenceImage();
        image.setReferenceImageId("reference");
        image.setProduct(product);
        image.setOrgId("org-a");
        image.setImageUrl("https://example/primary");
        product.getReferenceImages().add(image);
        var response = service.getPlanogramById("planogram").getProducts().getFirst();
        assertEquals("selection", response.getPlanogramProductId());
        assertEquals("product", response.getProductId());
        assertEquals("sku", response.getSkuCode());
        assertEquals("item", response.getItemCode());
        assertEquals(4, response.getExpectedQuantity());
        assertEquals(2, response.getExpectedRow());
        assertEquals(3, response.getExpectedOrder());
        assertEquals("A2", response.getExpectedPosition());
        assertEquals("https://example/primary", response.getReferenceImageUrl());
        assertEquals("reference", response.getReferenceImages().getFirst().getReferenceImageId());
        verify(products).findByProductIdAndOrgId("product", "org-a");
    }

    @Test void legacySingleAndNoReferenceProductsRemainReadable() {
        var empty = service.getPlanogramById("planogram").getProducts().getFirst();
        assertNull(empty.getReferenceImageUrl());
        assertTrue(empty.getReferenceImages().isEmpty());
        product.setReferenceImageUrl("https://example/legacy");
        var legacy = service.getPlanogramById("planogram").getProducts().getFirst();
        assertEquals("https://example/legacy", legacy.getReferenceImageUrl());
        assertEquals(1, legacy.getReferenceImages().size());
        assertEquals(4, legacy.getExpectedQuantity());
    }

    @Test void productsOutsideOrganizationRemainExcludedFromResponse() {
        when(products.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.empty());
        assertTrue(service.getPlanogramById("planogram").getProducts().isEmpty());
        verify(products, never()).findById(anyString());
        TenantContext.setTenantId("org-b");
        assertThrows(RuntimeException.class, () -> service.getPlanogramById("planogram"));
        verify(planograms).findByPlanogramIdAndOrgId("planogram", "org-b");
    }
}
