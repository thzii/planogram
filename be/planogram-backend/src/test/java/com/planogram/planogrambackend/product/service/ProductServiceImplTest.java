package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.dto.response.ProductResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductMapper;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.subcategory.repository.SubCategoryRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProductServiceImplTest {

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void duplicateSkuBehaviorRemainsUnchanged() {
        ProductRepository productRepository = mock(ProductRepository.class);
        BrandRepository brandRepository = mock(BrandRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        SubCategoryRepository subCategoryRepository = mock(SubCategoryRepository.class);
        ProductServiceImpl service = new ProductServiceImpl(
                productRepository,
                mock(ProductMapper.class),
                new ProductReferenceImageResponseMapper(),
                brandRepository,
                categoryRepository,
                subCategoryRepository
        );
        TenantContext.setTenantId("org-1");
        ProductRequest request = validRequest();
        when(productRepository.existsBySkuCodeAndOrgId("SKU-001", "org-1"))
                .thenReturn(true);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> service.createProduct(request)
        );

        assertEquals("SKU already exists: SKU-001", exception.getMessage());
        verifyNoInteractions(brandRepository, categoryRepository, subCategoryRepository);
    }

    @Test
    void createsProductWithThreeFiveAndEightReferenceImages() {
        TenantContext.setTenantId("org-1");

        for (int count : List.of(3, 5, 8)) {
            ProductRepository productRepository = mock(ProductRepository.class);
            ProductMapper productMapper = mock(ProductMapper.class);
            BrandRepository brandRepository = mock(BrandRepository.class);
            CategoryRepository categoryRepository = mock(CategoryRepository.class);
            Product product = new Product();
            Brand brand = new Brand();
            brand.setBrandId("brand-1");
            Category category = new Category();
            category.setCategoryId("category-1");

            when(brandRepository.findByBrandIdAndOrgId("brand-1", "org-1"))
                    .thenReturn(Optional.of(brand));
            when(categoryRepository.findByCategoryIdAndOrgId("category-1", "org-1"))
                    .thenReturn(Optional.of(category));
            when(productMapper.toEntity(any(ProductRequest.class))).thenReturn(product);
            when(productRepository.save(any(Product.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            when(productMapper.toResponse(any(Product.class))).thenReturn(new ProductResponse());

            ProductServiceImpl service = new ProductServiceImpl(
                    productRepository,
                    productMapper,
                    new ProductReferenceImageResponseMapper(),
                    brandRepository,
                    categoryRepository,
                    mock(SubCategoryRepository.class)
            );

            ProductResponse response = service.createProduct(validRequest(count));

            assertNotNull(response);
            assertEquals(count, product.getReferenceImages().size());
            assertEquals("ref-1", product.getReferenceImageUrl());
            assertEquals(count, response.getReferenceImages().size());
        }
    }

    @Test
    void generatesSkuAndAllowsMissingItemCodeOnCreate() {
        TenantContext.setTenantId("org-1");
        ProductRepository productRepository = mock(ProductRepository.class);
        ProductMapper productMapper = mock(ProductMapper.class);
        BrandRepository brandRepository = mock(BrandRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        Product product = new Product();
        Brand brand = new Brand();
        brand.setBrandId("brand-1");
        Category category = new Category();
        category.setCategoryId("category-1");
        ProductRequest request = validRequest();
        request.setSkuCode(" ");
        request.setItemCode(null);

        when(brandRepository.findByBrandIdAndOrgId("brand-1", "org-1"))
                .thenReturn(Optional.of(brand));
        when(categoryRepository.findByCategoryIdAndOrgId("category-1", "org-1"))
                .thenReturn(Optional.of(category));
        when(productMapper.toEntity(request)).thenReturn(product);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(productMapper.toResponse(any(Product.class))).thenReturn(new ProductResponse());
        ProductServiceImpl service = new ProductServiceImpl(
                productRepository,
                productMapper,
                new ProductReferenceImageResponseMapper(),
                brandRepository,
                categoryRepository,
                mock(SubCategoryRepository.class)
        );

        service.createProduct(request);

        assertTrue(product.getSkuCode().matches("SKU-[A-F0-9]{8}"));
        assertNull(product.getItemCode());
    }

    private ProductRequest validRequest() {
        return validRequest(3);
    }

    private ProductRequest validRequest(int referenceCount) {
        ProductRequest request = new ProductRequest();
        request.setSkuCode("SKU-001");
        request.setItemCode("ITEM-001");
        request.setProductName("Test product");
        request.setBrandId("brand-1");
        request.setCategoryId("category-1");
        request.setReferenceImageUrls(
                java.util.stream.IntStream.rangeClosed(1, referenceCount)
                        .mapToObj(index -> "ref-" + index)
                        .toList()
        );
        return request;
    }
}
