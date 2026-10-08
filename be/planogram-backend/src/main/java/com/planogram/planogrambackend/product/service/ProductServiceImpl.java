package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.dto.response.ProductResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductReferenceImage;
import com.planogram.planogrambackend.product.mapper.ProductMapper;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import com.planogram.planogrambackend.subcategory.repository.SubCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ProductReferenceImageResponseMapper referenceImageResponseMapper;

    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final SubCategoryRepository subCategoryRepository;

    @Override
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {

        String orgId = TenantContext.getTenantId();

        validateRequest(request);
        List<String> referenceUrls = ProductReferenceImagePolicy.normalizeAndValidate(request);

        // =========================
        // 1. Check duplicate SKU
        // =========================
        if (productRepository.existsBySkuCodeAndOrgId(
                request.getSkuCode().trim(),
                orgId
        )) {
            throw new RuntimeException(
                    "SKU already exists: " + request.getSkuCode()
            );
        }

        // =========================
        // 2. Check duplicate Item Code
        // =========================
        if (productRepository.existsByItemCodeAndOrgId(
                request.getItemCode().trim(),
                orgId
        )) {
            throw new RuntimeException(
                    "Item code already exists: " + request.getItemCode()
            );
        }

        // =========================
        // 3. Find Brand
        // =========================
        Brand brand = brandRepository
                .findByBrandIdAndOrgId(
                        request.getBrandId(),
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException("Brand not found")
                );

        // =========================
        // 4. Find Category
        // =========================
        Category category = categoryRepository
                .findByCategoryIdAndOrgId(
                        request.getCategoryId(),
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );

        // =========================
        // 5. Find SubCategory
        // =========================
        SubCategory subCategory = null;

        if (request.getSubCategoryId() != null &&
                !request.getSubCategoryId().trim().isEmpty()) {

            subCategory = subCategoryRepository
                    .findBySubCategoryIdAndOrgId(
                            request.getSubCategoryId(),
                            orgId
                    )
                    .orElseThrow(() ->
                            new RuntimeException("SubCategory not found")
                    );

            // SubCategory phải thuộc đúng Category
            if (!subCategory.getCategory()
                    .getCategoryId()
                    .equals(category.getCategoryId())) {

                throw new RuntimeException(
                        "SubCategory does not belong to the selected Category"
                );
            }
        }

        // =========================
        // 6. Create Product
        // =========================
        Product product = productMapper.toEntity(request);

        product.setProductId(UUID.randomUUID().toString());
        product.setOrgId(orgId);

        product.setBrand(brand);
        product.setCategory(category);
        product.setSubCategory(subCategory);
        applyReferenceImages(product, referenceUrls, request.getReferenceImageUrl());

        if (product.getIsActive() == null) {
            product.setIsActive(true);
        }

        Product savedProduct = productRepository.save(product);

        return toResponse(savedProduct);
    }

    @Override
    public List<ProductResponse> getAllProducts() {

        String orgId = TenantContext.getTenantId();

        return productRepository
                .findAllByOrgId(orgId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public ProductResponse getProductById(String id) {

        String orgId = TenantContext.getTenantId();

        Product product = productRepository
                .findByProductIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Product not found")
                );

        return toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(
            String id,
            ProductRequest request
    ) {

        String orgId = TenantContext.getTenantId();

        validateRequest(request);
        List<String> referenceUrls = ProductReferenceImagePolicy.normalizeAndValidate(request);

        Product product = productRepository
                .findByProductIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Product not found")
                );

        // =========================
        // 1. Check duplicate SKU
        // =========================
        if (productRepository.existsBySkuCodeAndOrgIdAndProductIdNot(
                request.getSkuCode().trim(),
                orgId,
                id
        )) {
            throw new RuntimeException(
                    "SKU already exists: " + request.getSkuCode()
            );
        }

        // =========================
        // 2. Check duplicate Item Code
        // =========================
        if (productRepository.existsByItemCodeAndOrgIdAndProductIdNot(
                request.getItemCode().trim(),
                orgId,
                id
        )) {
            throw new RuntimeException(
                    "Item code already exists: " + request.getItemCode()
            );
        }

        // =========================
        // 3. Find Brand
        // =========================
        Brand brand = brandRepository
                .findByBrandIdAndOrgId(
                        request.getBrandId(),
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException("Brand not found")
                );

        // =========================
        // 4. Find Category
        // =========================
        Category category = categoryRepository
                .findByCategoryIdAndOrgId(
                        request.getCategoryId(),
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );

        // =========================
        // 5. Find SubCategory
        // =========================
        SubCategory subCategory = null;

        if (request.getSubCategoryId() != null &&
                !request.getSubCategoryId().trim().isEmpty()) {

            subCategory = subCategoryRepository
                    .findBySubCategoryIdAndOrgId(
                            request.getSubCategoryId(),
                            orgId
                    )
                    .orElseThrow(() ->
                            new RuntimeException("SubCategory not found")
                    );

            if (!subCategory.getCategory()
                    .getCategoryId()
                    .equals(category.getCategoryId())) {

                throw new RuntimeException(
                        "SubCategory does not belong to the selected Category"
                );
            }
        }

        // =========================
        // 6. Update basic fields
        // =========================
        productMapper.updateEntityFromRequest(
                request,
                product
        );

        // =========================
        // 7. Update relationships
        // =========================
        product.setBrand(brand);
        product.setCategory(category);
        product.setSubCategory(subCategory);
        applyReferenceImages(product, referenceUrls, request.getReferenceImageUrl());

        Product updatedProduct = productRepository.save(product);

        return toResponse(updatedProduct);
    }

    private ProductResponse toResponse(Product product) {
        ProductResponse response = productMapper.toResponse(product);
        response.setReferenceImageUrl(referenceImageResponseMapper.primaryUrl(product));
        response.setReferenceImages(referenceImageResponseMapper.toResponses(product));
        return response;
    }

    private void applyReferenceImages(Product product, List<String> urls, String requestedPrimary) {
        if (urls == null) {
            return;
        }
        String oldPrimary = referenceImageResponseMapper.primaryUrl(product);
        String primary = ProductReferenceImagePolicy.trimToNull(requestedPrimary);
        if (primary == null) {
            primary = urls.contains(oldPrimary) ? oldPrimary : urls.getFirst();
        }

        List<ProductReferenceImage> images = product.getReferenceImages();
        if (images == null) {
            images = new ArrayList<>();
            product.setReferenceImages(images);
        }
        Map<String, ProductReferenceImage> existing = new LinkedHashMap<>();
        for (ProductReferenceImage image : images) {
            if (!Objects.equals(image.getOrgId(), product.getOrgId())
                    || image.getProduct() == null
                    || !Objects.equals(image.getProduct().getProductId(), product.getProductId())) {
                throw new IllegalStateException("Product reference ownership mismatch");
            }
            existing.putIfAbsent(ProductReferenceImagePolicy.trimToNull(image.getImageUrl()), image);
        }

        // Keep managed entities (and their IDs) for retained URLs. Remove only explicit omissions.
        images.removeIf(image -> {
            String url = ProductReferenceImagePolicy.trimToNull(image.getImageUrl());
            return !urls.contains(url) || existing.get(url) != image;
        });
        for (String url : urls) {
            ProductReferenceImage image = existing.get(url);
            if (image == null) {
                image = new ProductReferenceImage();
                image.setReferenceImageId(UUID.randomUUID().toString());
                image.setProduct(product);
                image.setOrgId(product.getOrgId());
                // This backend does not enable JPA auditing; satisfy the existing timestamp convention.
                LocalDateTime now = LocalDateTime.now();
                image.setCreatedAt(now);
                image.setUpdatedAt(now);
                images.add(image);
            }
            if (!url.equals(image.getImageUrl())) {
                image.setUpdatedAt(LocalDateTime.now());
            }
            image.setImageUrl(url);
        }
        product.setReferenceImageUrl(primary);
    }

    private void validateRequest(ProductRequest request) {

        if (request == null) {
            throw new RuntimeException("Product request is required");
        }

        if (request.getSkuCode() == null ||
                request.getSkuCode().trim().isEmpty()) {

            throw new RuntimeException("SKU code is required");
        }

        if (request.getItemCode() == null ||
                request.getItemCode().trim().isEmpty()) {

            throw new RuntimeException("Item code is required");
        }

        if (request.getProductName() == null ||
                request.getProductName().trim().isEmpty()) {

            throw new RuntimeException("Product name is required");
        }

        if (request.getBrandId() == null ||
                request.getBrandId().trim().isEmpty()) {

            throw new RuntimeException("Brand ID is required");
        }

        if (request.getCategoryId() == null ||
                request.getCategoryId().trim().isEmpty()) {

            throw new RuntimeException("Category ID is required");
        }
    }
}
