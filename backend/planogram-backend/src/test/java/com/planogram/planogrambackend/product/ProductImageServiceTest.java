package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.media.dto.StoredMedia;
import com.planogram.planogrambackend.media.enums.MediaPurpose;
import com.planogram.planogrambackend.media.service.MinioService;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import com.planogram.planogrambackend.product.repository.ProductImageRepository;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.product.service.ProductImageServiceImpl;
import com.planogram.planogrambackend.product.service.ProductEmbeddingService;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductImageServiceTest {

    private ProductRepository products;
    private ProductImageRepository images;
    private ProductImageEmbeddingRepository embeddings;
    private MinioService minio;
    private ProductEmbeddingService embeddingService;
    private StoreAccessService storeAccessService;
    private ProductImageServiceImpl service;
    private Product product;
    private ProductImage image;

    @BeforeEach
    void setup() throws Exception {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));
        products = mock(ProductRepository.class);
        images = mock(ProductImageRepository.class);
        embeddings = mock(ProductImageEmbeddingRepository.class);
        minio = mock(MinioService.class);
        embeddingService = mock(ProductEmbeddingService.class);
        storeAccessService = mock(StoreAccessService.class);
        when(storeAccessService.currentUserId()).thenReturn("user-admin");
        service = new ProductImageServiceImpl(products, images, embeddings, minio, embeddingService, storeAccessService);

        product = new Product();
        product.setProductId("product");
        product.setOrgId("org-a");
        when(products.findByProductIdAndOrgId("product", "org-a")).thenReturn(Optional.of(product));
        when(images.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(images.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        image = image("image", "one.png", "organizations/org-a/products/one.png");
        when(images.findByProductImageIdAndProductProductIdAndProductOrgId("image", "product", "org-a"))
                .thenReturn(Optional.of(image));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void multipleImagesPersistCanonicalMetadataAndFirstImageBecomesThumbnail() throws Exception {
        var first = file("first.png");
        var second = file("second.png");
        when(minio.upload(first, MediaPurpose.PRODUCT_REFERENCE)).thenReturn(
                stored("first.png", "organizations/org-a/products/first.png", 10));
        when(minio.upload(second, MediaPurpose.PRODUCT_REFERENCE)).thenReturn(
                stored("second.png", "organizations/org-a/products/second.png", 20));

        var result = service.uploadImages("product", List.of(first, second));

        assertEquals(2, result.size());
        var captor = ArgumentCaptor.forClass(ProductImage.class);
        verify(images, times(2)).saveAndFlush(captor.capture());
        assertEquals(List.of("first.png", "second.png"), captor.getAllValues().stream()
                .map(ProductImage::getOriginalFileName).toList());
        assertEquals(List.of(10L, 20L), captor.getAllValues().stream()
                .map(ProductImage::getFileSizeBytes).toList());
        assertTrue(captor.getAllValues().stream().allMatch(candidate -> candidate.getStatus() == ProductImageStatus.ACTIVE));
        assertTrue(captor.getAllValues().stream().allMatch(candidate -> "user-admin".equals(candidate.getCreatedBy())));
        assertEquals("organizations/org-a/products/first.png", product.getThumbnailObjectKey());
        assertEquals("/api/media/files/org-a/products/first.png", product.getThumbnailUrl());
        verify(embeddingService, times(2)).prepareConfiguredEmbedding(any(ProductImage.class));
    }

    @Test
    void partialFailureCompensatesAllObjectsUploadedByTheRequest() throws Exception {
        var first = file("first.png");
        var second = file("second.png");
        StoredMedia stored = stored("first.png", "organizations/org-a/products/first.png", 10);
        when(minio.upload(first, MediaPurpose.PRODUCT_REFERENCE)).thenReturn(stored);
        when(minio.upload(second, MediaPurpose.PRODUCT_REFERENCE)).thenThrow(new IllegalStateException("storage failure"));

        assertThrows(IllegalStateException.class, () -> service.uploadImages("product", List.of(first, second)));
        verify(minio).deleteFile(stored.objectKey());
    }

    @Test
    void crossOrganizationImageAccessIsRejectedWithoutUnscopedLookup() {
        TenantContext.setTenantId("org-b");
        assertThrows(ResponseStatusException.class, () -> service.getImage("product", "image"));
        verify(images).findByProductImageIdAndProductProductIdAndProductOrgId("image", "product", "org-b");
        verify(images, never()).findById(anyString());
    }

    @Test
    void activeImageCanBecomeThumbnail() {
        var response = service.setThumbnail("product", "image");
        assertTrue(response.isThumbnail());
        assertEquals(image.getImageUrl(), product.getThumbnailUrl());
        assertEquals(image.getObjectKey(), product.getThumbnailObjectKey());
        verify(products).save(product);
    }

    @Test
    void inactiveImageCannotBecomeThumbnail() {
        image.setStatus(ProductImageStatus.INACTIVE);
        ApiException exception = assertThrows(ApiException.class,
                () -> service.setThumbnail("product", "image"));
        assertEquals("INVALID_THUMBNAIL", exception.getCode());
        verify(products, never()).save(any());
    }

    @Test
    void disableIsSoftAndClearsMatchingThumbnailAndInactivatesEmbeddings() {
        product.setThumbnailUrl(image.getImageUrl());
        product.setThumbnailObjectKey(image.getObjectKey());
        ProductImageEmbedding embedding = embedding("embedding", "dinov2", "1");
        when(embeddings.findAllByProductImageProductImageIdOrderByCreatedAtAsc("image"))
                .thenReturn(List.of(embedding));
        var response = service.disableImage("product", "image");
        assertEquals(ProductImageStatus.INACTIVE, response.getStatus());
        assertNull(product.getThumbnailUrl());
        assertNull(product.getThumbnailObjectKey());
        assertEquals(ProductImageEmbeddingStatus.INACTIVE, embedding.getStatus());
        assertNull(embedding.getEmbeddingData());
        verify(embeddings).saveAll(List.of(embedding));
        verifyNoInteractions(minio);
    }

    @Test
    void embeddingMetadataSupportsMultipleModelVersionsWithoutExposingVectorData() {
        ProductImageEmbedding v1 = embedding("v1", "dinov2", "1");
        ProductImageEmbedding v2 = embedding("v2", "gcd", "2");
        when(embeddings.findAllByProductImageProductImageIdOrderByCreatedAtAsc("image"))
                .thenReturn(List.of(v1, v2));
        var result = service.getEmbeddings("product", "image");
        assertEquals(List.of("1", "2"), result.stream().map(e -> e.getModelVersion()).toList());
        assertEquals(List.of("dinov2", "gcd"), result.stream().map(e -> e.getModelName()).toList());
    }

    private ProductImage image(String id, String name, String key) {
        ProductImage value = new ProductImage();
        value.setProductImageId(id);
        value.setProduct(product);
        value.setImageUrl("/api/media/files/org-a/products/" + name);
        value.setObjectKey(key);
        value.setStatus(ProductImageStatus.ACTIVE);
        return value;
    }

    private ProductImageEmbedding embedding(String id, String model, String version) {
        ProductImageEmbedding value = new ProductImageEmbedding();
        value.setEmbeddingId(id);
        value.setProductImage(image);
        value.setModelName(model);
        value.setModelVersion(version);
        value.setEmbeddingType("IMAGE_FEATURE");
        value.setPreprocessingVersion("v1");
        value.setVectorDimension(768);
        value.setEmbeddingData("not returned");
        value.setStatus(ProductImageEmbeddingStatus.READY);
        value.setCreatedAt(LocalDateTime.now());
        return value;
    }

    private MockMultipartFile file(String name) {
        return new MockMultipartFile("files", name, "image/png", new byte[]{1});
    }

    private StoredMedia stored(String name, String key, long size) {
        return new StoredMedia("/api/media/files/org-a/products/" + name, key, name, "image/png", size);
    }
}
