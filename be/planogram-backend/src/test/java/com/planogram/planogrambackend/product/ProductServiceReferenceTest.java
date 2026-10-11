package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.media.service.MediaAccess;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductMapper;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.product.service.ProductServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductServiceReferenceTest {

    private ProductRepository products;
    private BrandRepository brands;
    private CategoryRepository categories;
    private ProductServiceImpl service;
    private Product existing;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        products = mock(ProductRepository.class);
        brands = mock(BrandRepository.class);
        categories = mock(CategoryRepository.class);
        service = new ProductServiceImpl(products, Mappers.getMapper(ProductMapper.class),
                new ProductReferenceImageResponseMapper(), brands, categories);

        Brand brand = new Brand();
        brand.setBrandId("brand");
        brand.setBrandName("Global Brand");
        brand.setIsActive(true);
        Category category = new Category();
        category.setCategoryId("category");
        category.setCategoryName("Global Category");
        category.setIsActive(true);
        when(brands.findByBrandId("brand")).thenReturn(Optional.of(brand));
        when(categories.findByCategoryId("category")).thenReturn(Optional.of(category));
        when(products.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        existing = new Product();
        existing.setProductId("product");
        existing.setOrgId("org-a");
        existing.setSkuCode("SKU-OLD");
        existing.setProductName("Original");
        existing.setBrand(brand);
        existing.setCategory(category);
        when(products.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.of(existing));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void createPersistsCanonicalFieldsAndOrganizationOwnership() {
        ProductRequest request = request();
        request.setBarcode(" 8930001 ");
        request.setDescription(" Product description ");
        request.setThumbnailUrl(" https://example/thumbnail.png ");
        request.setThumbnailObjectKey(" org-a/products/thumbnail.png ");

        var response = service.createProduct(request);

        var saved = org.mockito.ArgumentCaptor.forClass(Product.class);
        verify(products).save(saved.capture());
        assertEquals("org-a", saved.getValue().getOrgId());
        assertEquals("SKU-1", saved.getValue().getSkuCode());
        assertEquals("8930001", saved.getValue().getBarcode());
        assertEquals("Product description", saved.getValue().getDescription());
        assertEquals("https://example/thumbnail.png", saved.getValue().getThumbnailUrl());
        assertEquals("org-a/products/thumbnail.png", saved.getValue().getThumbnailObjectKey());
        assertEquals(response.getThumbnailUrl(), response.getReferenceImageUrl());
        assertEquals(response.getThumbnailUrl(), response.getReferenceImages().getFirst().getImageUrl());
        assertNull(response.getReferenceImages().getFirst().getReferenceImageId());
    }

    @Test
    void duplicateSkuWithinOrganizationIsRejected() {
        when(products.existsBySkuCodeAndOrgId("SKU-1", "org-a")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.createProduct(request()));
        verify(products, never()).save(any());
    }

    @Test
    void sameSkuAcrossOrganizationsUsesDifferentRepositoryScope() {
        service.createProduct(request());
        TenantContext.setTenantId("org-b");
        service.createProduct(request());

        verify(products).existsBySkuCodeAndOrgId("SKU-1", "org-a");
        verify(products).existsBySkuCodeAndOrgId("SKU-1", "org-b");
        verify(products, times(2)).save(any(Product.class));
    }

    @Test
    void productLookupIsAlwaysOrganizationScoped() {
        when(products.findAllByOrgId("org-a")).thenReturn(List.of(existing));
        assertEquals("product", service.getProductById("product").getProductId());
        assertEquals(1, service.getAllProducts().size());
        verify(products).findByProductIdAndOrgId("product", "org-a");
        verify(products).findAllByOrgId("org-a");
        verify(products, never()).findById(anyString());
    }

    @Test
    void crossOrganizationReadAndUpdateAreRejected() {
        TenantContext.setTenantId("org-b");
        assertThrows(RuntimeException.class, () -> service.getProductById("product"));
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request()));
        verify(products, times(2)).findByProductIdAndOrgId("product", "org-b");
        verify(products, never()).save(any());
    }

    @Test
    void managedThumbnailReferencesMustBelongToCurrentOrganization() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, List.of()));
        ProductRequest request = request();
        request.setThumbnailUrl(MediaAccess.PREFIX
                + "org-b/products/11111111-1111-4111-8111-111111111111.png");
        request.setThumbnailObjectKey(
                "organizations/org-b/products/11111111-1111-4111-8111-111111111111.png");

        var exception = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.createProduct(request));
        assertEquals(403, exception.getStatusCode().value());
        verify(products, never()).save(any());
    }

    @Test
    void updateChangesCanonicalFieldsAndPreservesOwnership() {
        ProductRequest request = request();
        request.setSkuCode(" SKU-NEW ");
        request.setProductName(" Updated product ");
        request.setBarcode("new-barcode");
        request.setIsActive(false);

        var response = service.updateProduct("product", request);

        assertEquals("org-a", existing.getOrgId());
        assertEquals("SKU-NEW", existing.getSkuCode());
        assertEquals("Updated product", existing.getProductName());
        assertEquals("new-barcode", existing.getBarcode());
        assertFalse(response.getIsActive());
        verify(products).existsBySkuCodeAndOrgIdAndProductIdNot("SKU-NEW", "org-a", "product");
        verify(products).save(existing);
    }

    @Test
    void globalBrandAndCategoryAreResolvedWithoutOrganizationPredicates() {
        service.createProduct(request());
        verify(brands).findByBrandId("brand");
        verify(categories).findByCategoryId("category");
    }

    @Test
    void nullableBrandAndCategoryMatchCanonicalSchema() {
        ProductRequest request = request();
        request.setBrandId(null);
        request.setCategoryId(null);
        var response = service.createProduct(request);
        assertNull(response.getBrandId());
        assertNull(response.getCategoryId());
    }

    @Test
    void inactiveGlobalReferenceCannotBeAssigned() {
        Brand inactive = new Brand();
        inactive.setBrandId("brand");
        inactive.setIsActive(false);
        when(brands.findByBrandId("brand")).thenReturn(Optional.of(inactive));
        assertThrows(RuntimeException.class, () -> service.createProduct(request()));
        verify(products, never()).save(any());
    }

    @Test
    void legacyItemAndSubcategoryInputsDoNotReachPersistenceQueries() {
        ProductRequest request = request();
        request.setItemCode("legacy-item");
        request.setSubCategoryId("legacy-subcategory");
        var response = service.createProduct(request);
        assertNull(response.getItemCode());
        assertNull(response.getSubCategoryId());
    }

    @Test
    void multipleLegacyImagesAreRejectedUntilProductImageTask() {
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/a", "https://example/b"));
        assertThrows(IllegalArgumentException.class, () -> service.createProduct(request));
        verify(products, never()).save(any());
    }

    private ProductRequest request() {
        ProductRequest request = new ProductRequest();
        request.setSkuCode("SKU-1");
        request.setProductName("Product One");
        request.setBrandId("brand");
        request.setCategoryId("category");
        request.setIsActive(true);
        return request;
    }
}
