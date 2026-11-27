package com.planogram.planogrambackend.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.product.dto.event.ProductEmbeddingRequestEvent;
import com.planogram.planogrambackend.product.dto.request.EmbeddingResultRequest;
import com.planogram.planogrambackend.product.dto.response.ProductImageEmbeddingResponse;
import com.planogram.planogrambackend.product.dto.response.RecognitionCandidateResponse;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import com.planogram.planogrambackend.product.repository.ProductImageRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class ProductEmbeddingServiceImpl implements ProductEmbeddingService {

    private static final double NORMALIZATION_TOLERANCE = 0.01d;

    private final ProductImageRepository imageRepository;
    private final ProductImageEmbeddingRepository embeddingRepository;
    private final ProductEmbeddingJobDispatcher dispatcher;
    private final ObjectMapper objectMapper;
    private final StoreAccessService storeAccessService;

    @Value("${EMBEDDING_MODEL_NAME:simgcd_dino_vitb16_rpc}")
    private String modelName;

    @Value("${EMBEDDING_MODEL_VERSION:rpc-c15c7d0897674120}")
    private String modelVersion;

    @Value("${EMBEDDING_TYPE:IMAGE_FEATURE}")
    private String embeddingType;

    @Value("${EMBEDDING_PREPROCESSING_VERSION:simgcd-rpc-center-224-v1}")
    private String preprocessingVersion;

    @Value("${EMBEDDING_VECTOR_DIMENSION:768}")
    private int vectorDimension;

    @Override
    @Transactional
    public ProductImageEmbeddingResponse prepareConfiguredEmbedding(ProductImage image) {
        validateConfiguredContract();
        if (image.getStatus() != ProductImageStatus.ACTIVE || !Boolean.TRUE.equals(image.getProduct().getIsActive())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Embeddings require an active product and product image");
        }
        var existing = embeddingRepository
                .findByProductImageProductImageIdAndModelNameAndModelVersionAndEmbeddingTypeAndPreprocessingVersion(
                        image.getProductImageId(), modelName, modelVersion, embeddingType, preprocessingVersion);
        if (existing.isPresent()) return toResponse(existing.get());
        ProductImageEmbedding embedding = createProcessingEmbedding(image);
        dispatcher.dispatchAfterCommit(toEvent(embedding));
        return toResponse(embedding);
    }

    @Override
    @Transactional
    public ProductImageEmbeddingResponse prepareConfiguredEmbedding(String productId, String imageId) {
        ProductImage image = findOwnedImage(productId, imageId);
        return prepareConfiguredEmbedding(image);
    }

    @Override
    @Transactional
    public ProductImageEmbeddingResponse retry(String productId, String imageId, String embeddingId) {
        ProductImage image = findOwnedImage(productId, imageId);
        ProductImageEmbedding embedding = embeddingRepository
                .findByEmbeddingIdAndProductImageProductOrgId(embeddingId, requireOrganization())
                .filter(candidate -> candidate.getProductImage().getProductImageId().equals(imageId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Embedding not found"));
        if (embedding.getStatus() != ProductImageEmbeddingStatus.FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a failed embedding can be retried");
        }
        if (image.getStatus() != ProductImageStatus.ACTIVE || !Boolean.TRUE.equals(image.getProduct().getIsActive())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Embeddings require an active product and product image");
        }
        embedding.setStatus(ProductImageEmbeddingStatus.PROCESSING);
        embedding.setEmbeddingData(null);
        embedding.setVectorRef(null);
        embedding = embeddingRepository.saveAndFlush(embedding);
        dispatcher.dispatchAfterCommit(toEvent(embedding));
        return toResponse(embedding);
    }

    @Override
    @Transactional
    public ProductImageEmbeddingResponse applyResult(String embeddingId, EmbeddingResultRequest request) {
        String orgId = requireOrganization();
        ProductImageEmbedding embedding = embeddingRepository
                .findByEmbeddingIdAndProductImageProductOrgId(embeddingId, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Embedding not found"));
        validateCallbackContract(embedding, request);

        if (embedding.getStatus() == ProductImageEmbeddingStatus.INACTIVE) return toResponse(embedding);
        if (embedding.getStatus() == ProductImageEmbeddingStatus.READY
                && request.getStatus() == ProductImageEmbeddingStatus.READY) {
            return toResponse(embedding);
        }
        if (embedding.getStatus() != ProductImageEmbeddingStatus.PROCESSING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Embedding is not processing");
        }

        ProductImage image = embedding.getProductImage();
        if (image.getStatus() != ProductImageStatus.ACTIVE || !Boolean.TRUE.equals(image.getProduct().getIsActive())) {
            embedding.setStatus(ProductImageEmbeddingStatus.INACTIVE);
            embedding.setEmbeddingData(null);
            embedding.setVectorRef(null);
            return toResponse(embeddingRepository.save(embedding));
        }

        if (request.getStatus() == ProductImageEmbeddingStatus.FAILED) {
            embedding.setStatus(ProductImageEmbeddingStatus.FAILED);
            embedding.setEmbeddingData(null);
            embedding.setVectorRef(null);
            log.warn("Embedding generation failed for {}: {}", embeddingId,
                    safeFailureReason(request.getFailureReason()));
            return toResponse(embeddingRepository.save(embedding));
        }

        List<Double> vector = validateVector(request.getVector(), embedding.getVectorDimension());
        try {
            embedding.setEmbeddingData(objectMapper.writeValueAsString(vector));
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Embedding vector cannot be serialized");
        }
        embedding.setVectorRef(null);
        embedding.setStatus(ProductImageEmbeddingStatus.READY);
        return toResponse(embeddingRepository.save(embedding));
    }

    @Override
    public List<RecognitionCandidateResponse> getRecognitionCandidates(
            String requestedModelName,
            String requestedModelVersion,
            String requestedEmbeddingType,
            String requestedPreprocessingVersion,
            Integer requestedVectorDimension) {
        String orgId = requireOrganization();
        requireText(requestedModelName, "Model name");
        requireText(requestedModelVersion, "Model version");
        requireText(requestedEmbeddingType, "Embedding type");
        requireText(requestedPreprocessingVersion, "Preprocessing version");
        if (requestedVectorDimension == null || requestedVectorDimension <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vector dimension must be positive");
        }
        return embeddingRepository.findRecognitionCandidates(orgId, requestedModelName, requestedModelVersion,
                        requestedEmbeddingType, requestedPreprocessingVersion, requestedVectorDimension)
                .stream().map(this::toCandidate).toList();
    }

    private ProductImageEmbedding createProcessingEmbedding(ProductImage image) {
        ProductImageEmbedding embedding = new ProductImageEmbedding();
        embedding.setEmbeddingId(UUID.randomUUID().toString());
        embedding.setProductImage(image);
        embedding.setModelName(modelName);
        embedding.setModelVersion(modelVersion);
        embedding.setEmbeddingType(embeddingType);
        embedding.setPreprocessingVersion(preprocessingVersion);
        embedding.setVectorDimension(vectorDimension);
        embedding.setStatus(ProductImageEmbeddingStatus.PROCESSING);
        embedding.setCreatedBy(currentActor());
        return embeddingRepository.saveAndFlush(embedding);
    }

    private ProductEmbeddingRequestEvent toEvent(ProductImageEmbedding embedding) {
        ProductImage image = embedding.getProductImage();
        return ProductEmbeddingRequestEvent.builder()
                .embeddingId(embedding.getEmbeddingId())
                .orgId(image.getProduct().getOrgId())
                .productId(image.getProduct().getProductId())
                .productImageId(image.getProductImageId())
                .imageUrl(image.getImageUrl())
                .modelName(embedding.getModelName())
                .modelVersion(embedding.getModelVersion())
                .embeddingType(embedding.getEmbeddingType())
                .preprocessingVersion(embedding.getPreprocessingVersion())
                .vectorDimension(embedding.getVectorDimension())
                .build();
    }

    private RecognitionCandidateResponse toCandidate(ProductImageEmbedding embedding) {
        List<Double> vector;
        try {
            vector = objectMapper.readValue(embedding.getEmbeddingData(), new TypeReference<>() {});
        } catch (Exception exception) {
            throw new IllegalStateException("Stored embedding vector is invalid", exception);
        }
        vector = validateVector(vector, embedding.getVectorDimension());
        return RecognitionCandidateResponse.builder()
                .productId(embedding.getProductImage().getProduct().getProductId())
                .productImageId(embedding.getProductImage().getProductImageId())
                .embeddingId(embedding.getEmbeddingId())
                .modelName(embedding.getModelName())
                .modelVersion(embedding.getModelVersion())
                .embeddingType(embedding.getEmbeddingType())
                .preprocessingVersion(embedding.getPreprocessingVersion())
                .vectorDimension(embedding.getVectorDimension())
                .vector(vector)
                .build();
    }

    private ProductImage findOwnedImage(String productId, String imageId) {
        return imageRepository.findByProductImageIdAndProductProductIdAndProductOrgId(
                        imageId, productId, requireOrganization())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product image not found"));
    }

    private void validateCallbackContract(ProductImageEmbedding embedding, EmbeddingResultRequest request) {
        if (request == null || (request.getStatus() != ProductImageEmbeddingStatus.READY
                && request.getStatus() != ProductImageEmbeddingStatus.FAILED)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Embedding result status must be READY or FAILED");
        }
        if (!embedding.getModelName().equals(request.getModelName())
                || !embedding.getModelVersion().equals(request.getModelVersion())
                || !embedding.getEmbeddingType().equals(request.getEmbeddingType())
                || !embedding.getPreprocessingVersion().equals(request.getPreprocessingVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Embedding model contract does not match");
        }
    }

    private List<Double> validateVector(List<Double> vector, int expectedDimension) {
        if (vector == null || vector.size() != expectedDimension) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Embedding vector dimension does not match");
        }
        double squaredNorm = 0d;
        for (Double value : vector) {
            if (value == null || !Double.isFinite(value)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Embedding vector must contain finite numbers");
            }
            squaredNorm += value * value;
        }
        double norm = Math.sqrt(squaredNorm);
        if (Math.abs(norm - 1d) > NORMALIZATION_TOLERANCE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Embedding vector must be L2-normalized");
        }
        return List.copyOf(vector);
    }

    private void validateConfiguredContract() {
        requireText(modelName, "Configured model name");
        requireText(modelVersion, "Configured model version");
        requireText(embeddingType, "Configured embedding type");
        requireText(preprocessingVersion, "Configured preprocessing version");
        if (vectorDimension <= 0) throw new IllegalStateException("Configured vector dimension must be positive");
    }

    private void requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " is required");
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

    private String safeFailureReason(String reason) {
        if (reason == null || reason.isBlank()) return "unspecified worker failure";
        String safe = reason.replace('\r', ' ').replace('\n', ' ').trim();
        return safe.substring(0, Math.min(safe.length(), 500));
    }

    private ProductImageEmbeddingResponse toResponse(ProductImageEmbedding embedding) {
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
}
