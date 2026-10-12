package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.media.dto.StoredMedia;
import com.planogram.planogrambackend.media.enums.MediaPurpose;
import com.planogram.planogrambackend.media.service.MinioService;
import com.planogram.planogrambackend.product.dto.response.ProductImageEmbeddingResponse;
import com.planogram.planogrambackend.product.dto.response.ProductImageResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import com.planogram.planogrambackend.product.repository.ProductImageRepository;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductImageServiceImpl implements ProductImageService {

    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final ProductImageEmbeddingRepository embeddingRepository;
    private final MinioService minioService;
    private final ProductEmbeddingService embeddingService;
    private final StoreAccessService storeAccessService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ProductImageResponse> uploadImages(String productId, List<MultipartFile> files) throws Exception {
        String orgId = requireOrganization();
        Product product = findOwnedProduct(productId, orgId);
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PRODUCT_IMAGE_REQUIRED",
                    "At least one image is required");
        }
        for (MultipartFile file : files) validateFileName(file);

        List<StoredMedia> uploaded = new ArrayList<>();
        List<ProductImageResponse> responses = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                StoredMedia stored = minioService.upload(file, MediaPurpose.PRODUCT_REFERENCE);
                uploaded.add(stored);
                ProductImage image = new ProductImage();
                image.setProductImageId(UUID.randomUUID().toString());
                image.setProduct(product);
                image.setImageUrl(stored.fileUrl());
                image.setObjectKey(stored.objectKey());
                image.setOriginalFileName(trimToNull(stored.originalFileName()));
                image.setMimeType(stored.mimeType());
                image.setFileSizeBytes(stored.fileSizeBytes());
                image.setStatus(ProductImageStatus.ACTIVE);
                image.setCreatedBy(currentActor());
                image.setUpdatedBy(currentActor());
                image = imageRepository.saveAndFlush(image);
                product.getImages().add(image);
                if (product.getThumbnailObjectKey() == null) {
                    product.setThumbnailUrl(image.getImageUrl());
                    product.setThumbnailObjectKey(image.getObjectKey());
                    product.setUpdatedBy(currentActor());
                    productRepository.save(product);
                }
                embeddingService.prepareConfiguredEmbedding(image);
                responses.add(toResponse(image));
            }
            return responses;
        } catch (Exception exception) {
            for (StoredMedia stored : uploaded) {
                try {
                    minioService.deleteFile(stored.objectKey());
                } catch (Exception cleanupFailure) {
                    exception.addSuppressed(cleanupFailure);
                }
            }
            throw exception;
        }
    }

    @Override
    public List<ProductImageResponse> getImages(String productId) {
        String orgId = requireOrganization();
        Product product = findOwnedProduct(productId, orgId);
        return imageRepository.findAllByProductProductIdAndProductOrgIdOrderByCreatedAtAsc(productId, orgId)
                .stream().map(image -> toResponse(image, product)).toList();
    }

    @Override
    public ProductImageResponse getImage(String productId, String imageId) {
        return toResponse(findOwnedImage(productId, imageId, requireOrganization()));
    }

    @Override
    @Transactional
    public ProductImageResponse disableImage(String productId, String imageId) {
        String orgId = requireOrganization();
        ProductImage image = findOwnedImage(productId, imageId, orgId);
        Product product = image.getProduct();
        image.setStatus(ProductImageStatus.INACTIVE);
        image.setUpdatedBy(currentActor());
        List<ProductImageEmbedding> embeddings = embeddingRepository
                .findAllByProductImageProductImageIdOrderByCreatedAtAsc(imageId);
        embeddings.forEach(embedding -> {
            embedding.setStatus(com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus.INACTIVE);
            embedding.setEmbeddingData(null);
            embedding.setVectorRef(null);
        });
        embeddingRepository.saveAll(embeddings);
        if (image.getObjectKey().equals(product.getThumbnailObjectKey())) {
            product.setThumbnailUrl(null);
            product.setThumbnailObjectKey(null);
            product.setUpdatedBy(currentActor());
            productRepository.save(product);
        }
        return toResponse(imageRepository.save(image), product);
    }

    @Override
    @Transactional
    public ProductImageResponse setThumbnail(String productId, String imageId) {
        ProductImage image = findOwnedImage(productId, imageId, requireOrganization());
        if (image.getStatus() != ProductImageStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_THUMBNAIL",
                    "Only an active product image can be a thumbnail");
        }
        Product product = image.getProduct();
        product.setThumbnailUrl(image.getImageUrl());
        product.setThumbnailObjectKey(image.getObjectKey());
        product.setUpdatedBy(currentActor());
        productRepository.save(product);
        return toResponse(image, product);
    }

    @Override
    public List<ProductImageEmbeddingResponse> getEmbeddings(String productId, String imageId) {
        ProductImage image = findOwnedImage(productId, imageId, requireOrganization());
        return embeddingRepository.findAllByProductImageProductImageIdOrderByCreatedAtAsc(image.getProductImageId())
                .stream().map(this::toEmbeddingResponse).toList();
    }

    private Product findOwnedProduct(String productId, String orgId) {
        return productRepository.findByProductIdAndOrgId(productId, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private ProductImage findOwnedImage(String productId, String imageId, String orgId) {
        return imageRepository.findByProductImageIdAndProductProductIdAndProductOrgId(imageId, productId, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product image not found"));
    }

    private ProductImageResponse toResponse(ProductImage image) {
        return toResponse(image, image.getProduct());
    }

    private ProductImageResponse toResponse(ProductImage image, Product product) {
        return ProductImageResponse.builder()
                .productImageId(image.getProductImageId())
                .productId(product.getProductId())
                .imageUrl(image.getImageUrl())
                .objectKey(image.getObjectKey())
                .originalFileName(image.getOriginalFileName())
                .mimeType(image.getMimeType())
                .fileSizeBytes(image.getFileSizeBytes())
                .status(image.getStatus())
                .thumbnail(image.getObjectKey().equals(product.getThumbnailObjectKey()))
                .createdAt(image.getCreatedAt())
                .createdBy(image.getCreatedBy())
                .updatedAt(image.getUpdatedAt())
                .updatedBy(image.getUpdatedBy())
                .build();
    }

    private ProductImageEmbeddingResponse toEmbeddingResponse(ProductImageEmbedding embedding) {
        return ProductImageEmbeddingResponse.builder()
                .embeddingId(embedding.getEmbeddingId())
                .productImageId(embedding.getProductImage().getProductImageId())
                .modelName(embedding.getModelName())
                .modelVersion(embedding.getModelVersion())
                .embeddingType(embedding.getEmbeddingType())
                .vectorDimension(embedding.getVectorDimension())
                .vectorRef(embedding.getVectorRef())
                .preprocessingVersion(embedding.getPreprocessingVersion())
                .status(embedding.getStatus())
                .createdAt(embedding.getCreatedAt())
                .createdBy(embedding.getCreatedBy())
                .build();
    }

    private void validateFileName(MultipartFile file) {
        if (file == null) return;
        String name = trimToNull(file.getOriginalFilename());
        if (name != null && name.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Original file name exceeds 255 characters");
        }
    }

    private String requireOrganization() {
        String orgId = TenantContext.getTenantId();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Organization context is required");
        }
        return orgId;
    }

    private String currentActor() {
        return storeAccessService.currentUserId();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
