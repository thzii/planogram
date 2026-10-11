package com.planogram.planogrambackend.product.dto.event;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ProductEmbeddingRequestEvent {
    @Builder.Default
    private final String eventType = "PRODUCT_IMAGE_EMBEDDING";
    private String embeddingId;
    private String orgId;
    private String productId;
    private String productImageId;
    private String imageUrl;
    private String modelName;
    private String modelVersion;
    private String embeddingType;
    private String preprocessingVersion;
    private Integer vectorDimension;
}
