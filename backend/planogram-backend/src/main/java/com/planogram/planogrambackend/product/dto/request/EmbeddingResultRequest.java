package com.planogram.planogrambackend.product.dto.request;

import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import lombok.Data;

import java.util.List;

@Data
public class EmbeddingResultRequest {
    private ProductImageEmbeddingStatus status;
    private String modelName;
    private String modelVersion;
    private String embeddingType;
    private String preprocessingVersion;
    private List<Double> vector;
    private String failureReason;
}
