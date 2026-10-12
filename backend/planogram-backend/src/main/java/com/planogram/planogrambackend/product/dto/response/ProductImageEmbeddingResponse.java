package com.planogram.planogrambackend.product.dto.response;

import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ProductImageEmbeddingResponse {
    private String embeddingId;
    private String productImageId;
    private String modelName;
    private String modelVersion;
    private String embeddingType;
    private Integer vectorDimension;
    private String vectorRef;
    private String preprocessingVersion;
    private ProductImageEmbeddingStatus status;
    private LocalDateTime createdAt;
    private String createdBy;
}
