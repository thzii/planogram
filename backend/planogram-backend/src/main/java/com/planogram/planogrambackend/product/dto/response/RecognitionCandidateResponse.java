package com.planogram.planogrambackend.product.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class RecognitionCandidateResponse {
    private String productId;
    private String productImageId;
    private String embeddingId;
    private String modelName;
    private String modelVersion;
    private String embeddingType;
    private String preprocessingVersion;
    private Integer vectorDimension;
    private List<Double> vector;
}
