package com.planogram.planogrambackend.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.product.dto.request.EmbeddingResultRequest;
import com.planogram.planogrambackend.product.dto.event.ProductEmbeddingRequestEvent;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import com.planogram.planogrambackend.product.repository.ProductImageRepository;
import com.planogram.planogrambackend.product.service.ProductEmbeddingJobDispatcher;
import com.planogram.planogrambackend.product.service.ProductEmbeddingServiceImpl;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductEmbeddingServiceTest {

    private ProductImageRepository images;
    private ProductImageEmbeddingRepository embeddings;
    private ProductEmbeddingJobDispatcher dispatcher;
    private StoreAccessService storeAccessService;
    private ProductEmbeddingServiceImpl service;
    private ProductImage image;
    private ProductImageEmbedding embedding;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        images = mock(ProductImageRepository.class);
        embeddings = mock(ProductImageEmbeddingRepository.class);
        dispatcher = mock(ProductEmbeddingJobDispatcher.class);
        storeAccessService = mock(StoreAccessService.class);
        when(storeAccessService.currentUserId()).thenReturn("user-admin");
        service = new ProductEmbeddingServiceImpl(images, embeddings, dispatcher, new ObjectMapper(), storeAccessService);
        ReflectionTestUtils.setField(service, "modelName", "dinov2_vits14");
        ReflectionTestUtils.setField(service, "modelVersion", "model-v1");
        ReflectionTestUtils.setField(service, "embeddingType", "IMAGE_FEATURE");
        ReflectionTestUtils.setField(service, "preprocessingVersion", "preprocess-v1");
        ReflectionTestUtils.setField(service, "vectorDimension", 3);

        Product product = new Product();
        product.setProductId("product-a");
        product.setOrgId("org-a");
        product.setIsActive(true);
        image = new ProductImage();
        image.setProductImageId("image-a");
        image.setProduct(product);
        image.setImageUrl("/api/media/files/org-a/products/image-a.png");
        image.setStatus(ProductImageStatus.ACTIVE);

        embedding = new ProductImageEmbedding();
        embedding.setEmbeddingId("embedding-a");
        embedding.setProductImage(image);
        embedding.setModelName("dinov2_vits14");
        embedding.setModelVersion("model-v1");
        embedding.setEmbeddingType("IMAGE_FEATURE");
        embedding.setPreprocessingVersion("preprocess-v1");
        embedding.setVectorDimension(3);
        embedding.setStatus(ProductImageEmbeddingStatus.PROCESSING);
        when(embeddings.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(embeddings.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void uploadPreparationCreatesOneProcessingRecordAndDispatchesOnce() {
        when(embeddings.findByProductImageProductImageIdAndModelNameAndModelVersionAndEmbeddingTypeAndPreprocessingVersion(
                "image-a", "dinov2_vits14", "model-v1", "IMAGE_FEATURE", "preprocess-v1"))
                .thenReturn(Optional.empty(), Optional.of(embedding));

        var created = service.prepareConfiguredEmbedding(image);
        var duplicate = service.prepareConfiguredEmbedding(image);

        assertEquals(ProductImageEmbeddingStatus.PROCESSING, created.getStatus());
        verify(embeddings).saveAndFlush(argThat(value -> "user-admin".equals(value.getCreatedBy())));
        assertEquals("embedding-a", duplicate.getEmbeddingId());
        verify(embeddings, times(1)).saveAndFlush(any(ProductImageEmbedding.class));
        ArgumentCaptor<ProductEmbeddingRequestEvent> event = ArgumentCaptor.forClass(ProductEmbeddingRequestEvent.class);
        verify(dispatcher, times(1)).dispatchAfterCommit(event.capture());
        assertEquals("PRODUCT_IMAGE_EMBEDDING", event.getValue().getEventType());
        assertEquals("org-a", event.getValue().getOrgId());
    }

    @Test
    void processingResultBecomesReadyOnlyAfterNormalizedVectorIsStored() {
        when(embeddings.findByEmbeddingIdAndProductImageProductOrgId("embedding-a", "org-a"))
                .thenReturn(Optional.of(embedding));
        var result = service.applyResult("embedding-a", result(ProductImageEmbeddingStatus.READY,
                List.of(1d, 0d, 0d), null));
        assertEquals(ProductImageEmbeddingStatus.READY, result.getStatus());
        assertEquals("[1.0,0.0,0.0]", embedding.getEmbeddingData());
    }

    @Test
    void invalidOrMismatchedVectorNeverBecomesReady() {
        when(embeddings.findByEmbeddingIdAndProductImageProductOrgId("embedding-a", "org-a"))
                .thenReturn(Optional.of(embedding));
        assertThrows(ResponseStatusException.class, () -> service.applyResult("embedding-a",
                result(ProductImageEmbeddingStatus.READY, List.of(1d, 1d), null)));
        assertEquals(ProductImageEmbeddingStatus.PROCESSING, embedding.getStatus());

        EmbeddingResultRequest mismatch = result(ProductImageEmbeddingStatus.READY, List.of(1d, 0d, 0d), null);
        mismatch.setModelVersion("other-model");
        assertThrows(ResponseStatusException.class, () -> service.applyResult("embedding-a", mismatch));
    }

    @Test
    void processingFailureClearsVectorAndBecomesFailed() {
        embedding.setEmbeddingData("[1,0,0]");
        when(embeddings.findByEmbeddingIdAndProductImageProductOrgId("embedding-a", "org-a"))
                .thenReturn(Optional.of(embedding));
        var result = service.applyResult("embedding-a",
                result(ProductImageEmbeddingStatus.FAILED, null, "missing MinIO file"));
        assertEquals(ProductImageEmbeddingStatus.FAILED, result.getStatus());
        assertNull(embedding.getEmbeddingData());
    }

    @Test
    void failedEmbeddingRetriesSameRowWithoutCreatingDuplicate() {
        embedding.setStatus(ProductImageEmbeddingStatus.FAILED);
        when(images.findByProductImageIdAndProductProductIdAndProductOrgId("image-a", "product-a", "org-a"))
                .thenReturn(Optional.of(image));
        when(embeddings.findByEmbeddingIdAndProductImageProductOrgId("embedding-a", "org-a"))
                .thenReturn(Optional.of(embedding));

        var retried = service.retry("product-a", "image-a", "embedding-a");
        assertEquals(ProductImageEmbeddingStatus.PROCESSING, retried.getStatus());
        verify(embeddings).saveAndFlush(embedding);
        verify(dispatcher).dispatchAfterCommit(any());
    }

    @Test
    void workerCannotReadAnotherOrganizationsEmbedding() {
        TenantContext.setTenantId("org-b");
        when(embeddings.findByEmbeddingIdAndProductImageProductOrgId("embedding-a", "org-b"))
                .thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> service.applyResult("embedding-a",
                result(ProductImageEmbeddingStatus.READY, List.of(1d, 0d, 0d), null)));
        verify(embeddings, never()).findById(anyString());
    }

    @Test
    void candidatesUseOnlyRepositorysOrganizationAndExactModelContract() {
        embedding.setStatus(ProductImageEmbeddingStatus.READY);
        embedding.setEmbeddingData("[1.0,0.0,0.0]");
        when(embeddings.findRecognitionCandidates("org-a", "dinov2_vits14", "model-v1",
                "IMAGE_FEATURE", "preprocess-v1", 3)).thenReturn(List.of(embedding));

        var result = service.getRecognitionCandidates(
                "dinov2_vits14", "model-v1", "IMAGE_FEATURE", "preprocess-v1", 3);
        assertEquals(1, result.size());
        assertEquals("product-a", result.getFirst().getProductId());
        assertEquals(List.of(1d, 0d, 0d), result.getFirst().getVector());
    }

    private EmbeddingResultRequest result(ProductImageEmbeddingStatus status, List<Double> vector, String failure) {
        EmbeddingResultRequest request = new EmbeddingResultRequest();
        request.setStatus(status);
        request.setModelName("dinov2_vits14");
        request.setModelVersion("model-v1");
        request.setEmbeddingType("IMAGE_FEATURE");
        request.setPreprocessingVersion("preprocess-v1");
        request.setVector(vector);
        request.setFailureReason(failure);
        return request;
    }
}
