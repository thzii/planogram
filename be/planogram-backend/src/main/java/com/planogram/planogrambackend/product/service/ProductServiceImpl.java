package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.media.service.MediaAccess;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.dto.response.ProductResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductMapper;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ProductReferenceImageResponseMapper referenceImageResponseMapper;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    @Override
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String orgId = requireOrganization();
        validateRequest(request);
        String skuCode = request.getSkuCode().trim();
        if (productRepository.existsBySkuCodeAndOrgId(skuCode, orgId)) {
            throw new RuntimeException("SKU already exists: " + skuCode);
        }

        Product product = productMapper.toEntity(request);
        product.setProductId(UUID.randomUUID().toString());
        product.setOrgId(orgId);
        product.setSkuCode(skuCode);
        product.setProductName(request.getProductName().trim());
        product.setBrand(resolveBrand(request.getBrandId()));
        product.setCategory(resolveCategory(request.getCategoryId()));
        applyCanonicalOptionalFields(product, request);
        applyThumbnail(product, ProductReferenceImagePolicy.normalizeAndValidate(request));
        if (product.getIsActive() == null) product.setIsActive(true);
        return toResponse(productRepository.save(product));
    }

    @Override
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAllByOrgId(requireOrganization()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public ProductResponse getProductById(String id) {
        return toResponse(findOwnedProduct(id, requireOrganization()));
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(String id, ProductRequest request) {
        String orgId = requireOrganization();
        validateRequest(request);
        Product product = findOwnedProduct(id, orgId);
        String skuCode = request.getSkuCode().trim();
        if (productRepository.existsBySkuCodeAndOrgIdAndProductIdNot(skuCode, orgId, id)) {
            throw new RuntimeException("SKU already exists: " + skuCode);
        }

        productMapper.updateEntityFromRequest(request, product);
        product.setSkuCode(skuCode);
        product.setProductName(request.getProductName().trim());
        product.setBrand(resolveBrand(request.getBrandId()));
        product.setCategory(resolveCategory(request.getCategoryId()));
        applyCanonicalOptionalFields(product, request);
        applyThumbnail(product, ProductReferenceImagePolicy.normalizeAndValidate(request));
        return toResponse(productRepository.save(product));
    }

    private Product findOwnedProduct(String id, String orgId) {
        return productRepository.findByProductIdAndOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private Brand resolveBrand(String brandId) {
        String normalized = ProductReferenceImagePolicy.trimToNull(brandId);
        if (normalized == null) return null;
        return brandRepository.findByBrandId(normalized)
                .filter(brand -> Boolean.TRUE.equals(brand.getIsActive()))
                .orElseThrow(() -> new RuntimeException("Active brand not found"));
    }

    private Category resolveCategory(String categoryId) {
        String normalized = ProductReferenceImagePolicy.trimToNull(categoryId);
        if (normalized == null) return null;
        return categoryRepository.findByCategoryId(normalized)
                .filter(category -> Boolean.TRUE.equals(category.getIsActive()))
                .orElseThrow(() -> new RuntimeException("Active category not found"));
    }

    private void applyCanonicalOptionalFields(Product product, ProductRequest request) {
        product.setBarcode(ProductReferenceImagePolicy.trimToNull(request.getBarcode()));
        product.setDescription(ProductReferenceImagePolicy.trimToNull(request.getDescription()));
        if (request.getThumbnailObjectKey() != null) {
            String objectKey = ProductReferenceImagePolicy.trimToNull(request.getThumbnailObjectKey());
            if (objectKey != null && objectKey.startsWith("organizations/")) {
                MediaAccess.requireOwnedObjectKey(objectKey);
            }
            product.setThumbnailObjectKey(objectKey);
        }
    }

    private void applyThumbnail(Product product, List<String> thumbnailUrls) {
        if (thumbnailUrls != null) {
            String thumbnailUrl = thumbnailUrls.getFirst();
            if (thumbnailUrl.startsWith(MediaAccess.PREFIX)) {
                MediaAccess.requireOwnedUrl(thumbnailUrl);
            }
            product.setThumbnailUrl(thumbnailUrl);
        }
    }

    private ProductResponse toResponse(Product product) {
        ProductResponse response = productMapper.toResponse(product);
        response.setReferenceImages(referenceImageResponseMapper.toResponses(product));
        return response;
    }

    private void validateRequest(ProductRequest request) {
        if (request == null) throw new RuntimeException("Product request is required");
        if (ProductReferenceImagePolicy.trimToNull(request.getSkuCode()) == null) {
            throw new RuntimeException("SKU code is required");
        }
        if (ProductReferenceImagePolicy.trimToNull(request.getProductName()) == null) {
            throw new RuntimeException("Product name is required");
        }
    }

    private String requireOrganization() {
        String orgId = TenantContext.getTenantId();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new RuntimeException("Organization context is required");
        }
        return orgId;
    }
}
