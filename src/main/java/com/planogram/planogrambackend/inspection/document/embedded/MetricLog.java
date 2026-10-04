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
public class MetricLog {
    @JsonProperty("metricType")
    @Field("MetricType")
    private String metricType;

    @JsonProperty("brand")
    @Field("Brand")
    private String brand;

    @JsonProperty("category")
    @Field("Category")
    private String category;

    @JsonProperty("actualValue")
    @Field("ActualValue")
    private Double actualValue;

    @JsonProperty("expectedValue")
    @Field("ExpectedValue")
    private Double expectedValue;

    @JsonProperty("gapValue")
    @Field("GapValue")
    private Double gapValue;
}