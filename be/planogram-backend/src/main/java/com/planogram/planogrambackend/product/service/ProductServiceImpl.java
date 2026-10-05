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
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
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
        String skuCode = resolveCreateSkuCode(request.getSkuCode(), orgId);
        String itemCode = trimToNull(request.getItemCode());
        List<String> referenceImageUrls =
                ProductReferenceImagePolicy.normalizeAndValidate(request);

        // =========================
        // 1. Check duplicate SKU
        // =========================
        if (productRepository.existsBySkuCodeAndOrgId(
                skuCode,
                orgId
        )) {
            throw new RuntimeException(
                    "SKU already exists: " + skuCode
            );
        }

        // =========================
        // 2. Check duplicate Item Code
        // =========================
        if (itemCode != null && productRepository.existsByItemCodeAndOrgId(
                itemCode, orgId)) {
            throw new RuntimeException(
                    "Item code already exists: " + itemCode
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
        product.setSkuCode(skuCode);
        product.setItemCode(itemCode);

        product.setBrand(brand);
        product.setCategory(category);
        product.setSubCategory(subCategory);
        replaceReferenceImages(product, referenceImageUrls, orgId);

        if (product.getIsActive() == null) {
            product.setIsActive(true);
        }

        Product savedProduct = productRepository.save(product);

        return toResponse(savedProduct);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {

        String orgId = TenantContext.getTenantId();

        return productRepository
                .findAllByOrgId(orgId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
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

        Product product = productRepository
                .findByProductIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Product not found")
                );

        String skuCode = trimToNull(request.getSkuCode());
        if (skuCode == null) {
            skuCode = product.getSkuCode();
        }
        String itemCode = trimToNull(request.getItemCode());

        // =========================
        // 1. Check duplicate SKU
        // =========================
        if (productRepository.existsBySkuCodeAndOrgIdAndProductIdNot(
                skuCode,
                orgId,
                id
        )) {
            throw new RuntimeException(
                    "SKU already exists: " + skuCode
            );
        }

        // =========================
        // 2. Check duplicate Item Code
        // =========================
        if (itemCode != null && productRepository.existsByItemCodeAndOrgIdAndProductIdNot(
                itemCode, orgId, id)) {
            throw new RuntimeException(
                    "Item code already exists: " + itemCode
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
        product.setSkuCode(skuCode);
        product.setItemCode(itemCode);

        // =========================
        // 7. Update relationships
        // =========================
        product.setBrand(brand);
        product.setCategory(category);
        product.setSubCategory(subCategory);

        if (request.getReferenceImageUrls() != null ||
                request.getReferenceImageUrl() != null) {
            List<String> referenceImageUrls =
                    ProductReferenceImagePolicy.normalizeAndValidate(request);
            replaceReferenceImages(product, referenceImageUrls, orgId);
        }

        Product updatedProduct = productRepository.save(product);

        return toResponse(updatedProduct);
    }

    private void replaceReferenceImages(
            Product product,
            List<String> referenceImageUrls,
            String orgId
    ) {
        product.getReferenceImages().clear();

        for (String imageUrl : referenceImageUrls) {
            ProductReferenceImage referenceImage =
                    new ProductReferenceImage();
            referenceImage.setReferenceImageId(
                    UUID.randomUUID().toString()
            );
            referenceImage.setProduct(product);
            referenceImage.setImageUrl(imageUrl);
            referenceImage.setOrgId(orgId);
            referenceImage.setCreatedAt(LocalDateTime.now());
            product.getReferenceImages().add(referenceImage);
        }

        product.setReferenceImageUrl(referenceImageUrls.getFirst());
    }

    private ProductResponse toResponse(Product product) {
        ProductResponse response = productMapper.toResponse(product);
        response.setReferenceImages(
                referenceImageResponseMapper.toResponses(product)
        );
        response.setReferenceImageUrl(
                referenceImageResponseMapper.primaryUrl(product)
        );
        return response;
    }

    private void validateRequest(ProductRequest request) {

        if (request == null) {
            throw new RuntimeException("Product request is required");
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

    private String resolveCreateSkuCode(String requestedSkuCode, String orgId) {
        String normalized = trimToNull(requestedSkuCode);
        if (normalized != null) {
            return normalized;
        }

        String generated;
        do {
            generated = "SKU-" + UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 8)
                    .toUpperCase();
        } while (productRepository.existsBySkuCodeAndOrgId(generated, orgId));
        return generated;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
