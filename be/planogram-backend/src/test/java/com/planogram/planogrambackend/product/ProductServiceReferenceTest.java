package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductReferenceImage;
import com.planogram.planogrambackend.product.mapper.ProductMapper;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.product.service.ProductServiceImpl;
import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import com.planogram.planogrambackend.subcategory.repository.SubCategoryRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductServiceReferenceTest {
    private ProductRepository repository;
    private BrandRepository brands;
    private CategoryRepository categories;
    private SubCategoryRepository subCategories;
    private ProductServiceImpl service;
    private Product product;
    private Brand brand;
    private Category category;

    @BeforeEach void setup() {
        TenantContext.setTenantId("org-a");
        repository = mock(ProductRepository.class);
        brands = mock(BrandRepository.class);
        categories = mock(CategoryRepository.class);
        subCategories = mock(SubCategoryRepository.class);
        service = new ProductServiceImpl(repository, Mappers.getMapper(ProductMapper.class),
                new ProductReferenceImageResponseMapper(), brands, categories, subCategories);
        brand = new Brand();
        brand.setBrandId("brand");
        brand.setBrandName("Brand");
        brand.setOrgId("org-a");
        category = new Category();
        category.setCategoryId("category");
        category.setCategoryName("Category");
        category.setOrgId("org-a");
        when(brands.findByBrandIdAndOrgId("brand", "org-a")).thenReturn(Optional.of(brand));
        when(categories.findByCategoryIdAndOrgId("category", "org-a")).thenReturn(Optional.of(category));
        when(repository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        product = new Product();
        product.setProductId("product");
        product.setOrgId("org-a");
        product.setSkuCode("sku");
        product.setItemCode("item");
        product.setProductName("Original");
        product.setBrand(brand);
        product.setCategory(category);
        when(repository.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.of(product));
    }

    @AfterEach void cleanup() { TenantContext.clear(); }

    @Test void createWithoutReferencesPreservesLegacyProductFieldsAndDefaults() {
        var response = service.createProduct(request());
        assertNotNull(response.getProductId());
        assertEquals("sku", response.getSkuCode());
        assertEquals("item", response.getItemCode());
        assertEquals("Updated", response.getProductName());
        assertEquals("brand", response.getBrandId());
        assertEquals("Category", response.getCategoryName());
        assertTrue(response.getIsActive());
        assertNull(response.getReferenceImageUrl());
        assertTrue(response.getReferenceImages().isEmpty());
        verify(repository).existsBySkuCodeAndOrgId("sku", "org-a");
        verify(repository).existsByItemCodeAndOrgId("item", "org-a");
    }

    @Test void legacySingleReferenceCreatesOwnedStableIdentity() {
        ProductRequest request = request();
        request.setReferenceImageUrl(" https://example/a ");
        var response = service.createProduct(request);
        var saved = org.mockito.ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        var image = saved.getValue().getReferenceImages().getFirst();
        assertEquals("org-a", image.getOrgId());
        assertSame(saved.getValue(), image.getProduct());
        assertNotNull(image.getReferenceImageId());
        assertNotNull(image.getCreatedAt());
        assertNotNull(image.getUpdatedAt());
        assertEquals(image.getReferenceImageId(), response.getReferenceImages().getFirst().getReferenceImageId());
        assertEquals("https://example/a", response.getReferenceImageUrl());
    }

    @Test void createsTwoTrimmedDistinctReferencesAndKeepsSelectedFirstPrimary() {
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of(" https://example/b ", "https://example/a", "https://example/b"));
        request.setIsActive(false);
        var response = service.createProduct(request);
        assertEquals(2, response.getReferenceImages().size());
        assertEquals("https://example/b", response.getReferenceImageUrl());
        assertEquals("https://example/b", response.getReferenceImages().getFirst().getImageUrl());
        assertFalse(response.getIsActive());
    }

    @Test void omittedReferencesPreserveManagedCollectionIdsAndPrimaryDuringBasicEdit() {
        ProductReferenceImage image = addReference("id-a", "https://example/a");
        var collection = product.getReferenceImages();
        var response = service.updateProduct("product", request());
        assertSame(collection, product.getReferenceImages());
        assertSame(image, product.getReferenceImages().getFirst());
        assertEquals("id-a", response.getReferenceImages().getFirst().getReferenceImageId());
        assertEquals("https://example/a", response.getReferenceImageUrl());
        assertEquals("Updated", product.getProductName());
    }

    @Test void omittedReferencesAlsoPreserveLegacySingleUrlWithoutBackfill() {
        product.setReferenceImageUrl("https://example/legacy");
        var response = service.updateProduct("product", request());
        assertEquals("https://example/legacy", product.getReferenceImageUrl());
        assertTrue(product.getReferenceImages().isEmpty());
        assertEquals("https://example/legacy", response.getReferenceImages().getFirst().getImageUrl());
    }

    @Test void nonemptyReplacementRemovesOnlyOmittedUrlsAndPreservesRetainedIdAndPrimary() {
        ProductReferenceImage retained = addReference("id-retained", "https://example/retained");
        LocalDateTime originalTimestamp = LocalDateTime.of(2026, 1, 1, 0, 0);
        retained.setCreatedAt(originalTimestamp);
        retained.setUpdatedAt(originalTimestamp);
        addReference("id-removed", "https://example/removed");
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/new", " https://example/retained "));
        var response = service.updateProduct("product", request);
        assertEquals(2, product.getReferenceImages().size());
        assertTrue(product.getReferenceImages().contains(retained));
        assertEquals(originalTimestamp, retained.getCreatedAt());
        assertEquals(originalTimestamp, retained.getUpdatedAt());
        assertFalse(product.getReferenceImages().stream().anyMatch(i -> "id-removed".equals(i.getReferenceImageId())));
        assertEquals("https://example/retained", response.getReferenceImageUrl());
        assertEquals("id-retained", response.getReferenceImages().getFirst().getReferenceImageId());
    }

    @Test void repeatingSameReplacementDoesNotRegenerateReferenceIdentities() {
        addReference("id-a", "https://example/a");
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/a", "https://example/b"));
        var first = service.updateProduct("product", request).getReferenceImages();
        var second = service.updateProduct("product", request).getReferenceImages();
        assertEquals(first, second);
    }

    @Test void replacementWithoutOldPrimarySelectsFirstSubmittedUrlDeterministically() {
        addReference("id-old", "https://example/old");
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/b", "https://example/a"));
        assertEquals("https://example/b", service.updateProduct("product", request).getReferenceImageUrl());
    }

    @Test void replacementPreservesDeterministicFallbackPrimaryWhenLegacyColumnIsNull() {
        addReference("id-a", "https://example/a");
        addReference("id-b", "https://example/b");
        product.setReferenceImageUrl(null);
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/b", "https://example/a"));
        assertEquals("https://example/a", service.updateProduct("product", request).getReferenceImageUrl());
    }

    @Test void explicitlySubmittedLegacyPrimaryCanDeliberatelyChangePrimary() {
        addReference("id-a", "https://example/a");
        addReference("id-b", "https://example/b");
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/a", "https://example/b"));
        request.setReferenceImageUrl(" https://example/b ");
        assertEquals("https://example/b", service.updateProduct("product", request).getReferenceImageUrl());
    }

    @Test void legacySingleUrlUpdateStillReplacesImage() {
        addReference("id-old", "https://example/old");
        ProductRequest request = request();
        request.setReferenceImageUrl("https://example/new");
        var response = service.updateProduct("product", request);
        assertEquals("https://example/new", response.getReferenceImageUrl());
        assertEquals(1, response.getReferenceImages().size());
    }

    @Test void emptyListRejectsBeforeAnyExistingFieldsOrReferencesAreChanged() {
        ProductReferenceImage retained = addReference("id-a", "https://example/a");
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of());
        assertThrows(IllegalArgumentException.class, () -> service.updateProduct("product", request));
        assertEquals("Original", product.getProductName());
        assertSame(retained, product.getReferenceImages().getFirst());
        assertEquals("https://example/a", product.getReferenceImageUrl());
        verify(repository, never()).save(any());
    }

    @Test void moreThanEightReferencesRejectBeforePersistence() {
        ProductRequest request = request();
        request.setReferenceImageUrls(IntStream.range(0, 9).mapToObj(i -> "https://example/" + i).toList());
        assertThrows(IllegalArgumentException.class, () -> service.createProduct(request));
        verify(repository, never()).save(any());
    }

    @Test void requiredSkuAndItemCodeRemainRequiredOnCreateAndUpdate() {
        ProductRequest request = request();
        request.setSkuCode(" ");
        assertThrows(RuntimeException.class, () -> service.createProduct(request));
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request));
        request.setSkuCode("sku");
        request.setItemCode(null);
        assertThrows(RuntimeException.class, () -> service.createProduct(request));
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request));
        verify(repository, never()).save(any());
    }

    @Test void existingDuplicateSkuAndItemChecksStillPreventCreateAndUpdate() {
        when(repository.existsBySkuCodeAndOrgId("sku", "org-a")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.createProduct(request()));
        when(repository.existsBySkuCodeAndOrgId("sku", "org-a")).thenReturn(false);
        when(repository.existsByItemCodeAndOrgId("item", "org-a")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.createProduct(request()));
        when(repository.existsBySkuCodeAndOrgIdAndProductIdNot("sku", "org-a", "product")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request()));
        when(repository.existsBySkuCodeAndOrgIdAndProductIdNot("sku", "org-a", "product")).thenReturn(false);
        when(repository.existsByItemCodeAndOrgIdAndProductIdNot("item", "org-a", "product")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request()));
        verify(repository, never()).save(any());
    }

    @Test void detailAndListRemainOrganizationScopedAndExposeReferences() {
        addReference("id-a", "https://example/a");
        when(repository.findAllByOrgId("org-a")).thenReturn(List.of(product));
        assertEquals("id-a", service.getProductById("product").getReferenceImages().getFirst().getReferenceImageId());
        assertEquals("item", service.getAllProducts().getFirst().getItemCode());
        verify(repository).findByProductIdAndOrgId("product", "org-a");
        verify(repository).findAllByOrgId("org-a");
        verify(repository, never()).findById(anyString());
    }

    @Test void anotherOrganizationCannotReadOrUpdateProductOrReferences() {
        addReference("id-a", "https://example/a");
        TenantContext.setTenantId("org-b");
        assertThrows(RuntimeException.class, () -> service.getProductById("product"));
        ProductRequest request = request();
        request.setReferenceImageUrls(List.of("https://example/b"));
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request));
        assertEquals("https://example/a", product.getReferenceImageUrl());
        verify(repository, never()).save(any());
        verify(repository, times(2)).findByProductIdAndOrgId("product", "org-b");
    }

    @Test void brandAndCategoryOwnershipAndSubcategoryParentValidationRemain() {
        when(brands.findByBrandIdAndOrgId("brand", "org-a")).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> service.createProduct(request()));
        when(brands.findByBrandIdAndOrgId("brand", "org-a")).thenReturn(Optional.of(brand));
        when(categories.findByCategoryIdAndOrgId("category", "org-a")).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> service.createProduct(request()));
        when(categories.findByCategoryIdAndOrgId("category", "org-a")).thenReturn(Optional.of(category));
        Category otherCategory = new Category();
        otherCategory.setCategoryId("other");
        SubCategory subCategory = new SubCategory();
        subCategory.setCategory(otherCategory);
        when(subCategories.findBySubCategoryIdAndOrgId("sub", "org-a")).thenReturn(Optional.of(subCategory));
        ProductRequest request = request();
        request.setSubCategoryId("sub");
        assertThrows(RuntimeException.class, () -> service.updateProduct("product", request));
        verify(repository, never()).save(any());
    }

    private ProductRequest request() {
        ProductRequest request = new ProductRequest();
        request.setSkuCode("sku");
        request.setItemCode("item");
        request.setProductName("Updated");
        request.setBrandId("brand");
        request.setCategoryId("category");
        request.setIsActive(true);
        return request;
    }

    private ProductReferenceImage addReference(String id, String url) {
        ProductReferenceImage image = new ProductReferenceImage();
        image.setReferenceImageId(id);
        image.setProduct(product);
        image.setOrgId(product.getOrgId());
        image.setImageUrl(url);
        product.getReferenceImages().add(image);
        if (product.getReferenceImageUrl() == null) {
            product.setReferenceImageUrl(url);
        }
        return image;
    }
}
