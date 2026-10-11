package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.request.EmbeddingResultRequest;
import com.planogram.planogrambackend.product.dto.response.ProductImageEmbeddingResponse;
import com.planogram.planogrambackend.product.dto.response.RecognitionCandidateResponse;
import com.planogram.planogrambackend.product.entity.ProductImage;

import java.util.List;

public interface ProductEmbeddingService {
    ProductImageEmbeddingResponse prepareConfiguredEmbedding(ProductImage image);
    ProductImageEmbeddingResponse prepareConfiguredEmbedding(String productId, String imageId);
    ProductImageEmbeddingResponse retry(String productId, String imageId, String embeddingId);
    ProductImageEmbeddingResponse applyResult(String embeddingId, EmbeddingResultRequest request);
    List<RecognitionCandidateResponse> getRecognitionCandidates(
            String modelName, String modelVersion, String embeddingType,
            String preprocessingVersion, Integer vectorDimension);
}
