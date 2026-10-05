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
public class DetectedObject {
    @JsonProperty("objectID")
    @Field("ObjectID")
    private String objectId;

    @JsonProperty("productID")
    @Field("ProductID")
    private String productId;

    @JsonProperty("objectType")
    @Field("ObjectType")
    private String objectType;

    @JsonProperty("detectedRowIndex")
    @Field("DetectedRowIndex")
    private Integer detectedRowIndex; // 1-based, top to bottom

    @JsonProperty("detectedOrder")
    @Field("DetectedOrder")
    private Integer detectedOrder; // 1-based, left to right within the detected row

    @JsonProperty("bboxX")
    @Field("BBox_X")
    private Integer bboxX;

    @JsonProperty("bboxY")
    @Field("BBox_Y")
    private Integer bboxY;

    @JsonProperty("bboxW")
    @Field("BBox_W")
    private Integer bboxW;

    @JsonProperty("bboxH")
    @Field("BBox_H")
    private Integer bboxH;

    @JsonProperty("confidenceScore")
    @Field("ConfidenceScore")
    private Double confidenceScore;
}
