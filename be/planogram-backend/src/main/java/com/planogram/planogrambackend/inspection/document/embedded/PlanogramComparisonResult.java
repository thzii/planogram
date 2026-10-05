package com.planogram.planogrambackend.inspection.document.embedded;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PlanogramComparisonResult {
    @JsonProperty("comparisonID")
    @Field("ComparisonID")
    private String comparisonId;

    @JsonProperty("detectionID")
    @Field("DetectionID")
    private String detectionId;

    @Field("Status")
    private String status;

    @JsonProperty("productID")
    @Field("ProductID")
    private String productId;

    @Field("ExpectedRow")
    private Integer expectedRow;

    @Field("ExpectedOrder")
    private Integer expectedOrder;

    @Field("ExpectedQuantity")
    private Integer expectedQuantity;

    @Field("DetectedRow")
    private Integer detectedRow;

    @Field("DetectedOrder")
    private Integer detectedOrder;

    @Field("BBox_X")
    private Integer bboxX;

    @Field("BBox_Y")
    private Integer bboxY;

    @Field("BBox_W")
    private Integer bboxW;

    @Field("BBox_H")
    private Integer bboxH;

    @Field("ConfidenceScore")
    private Double confidenceScore;
}
