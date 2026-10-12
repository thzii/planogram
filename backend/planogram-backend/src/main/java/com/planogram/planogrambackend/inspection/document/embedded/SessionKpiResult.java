package com.planogram.planogrambackend.inspection.document.embedded;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SessionKpiResult {
    @JsonProperty("kpiType")
    @Field("KpiType")
    private String kpiType;

    @JsonProperty("score")
    @Field("Score")
    private Double score;

    @JsonProperty("violationCount")
    @Field("ViolationCount")
    private Integer violationCount;

    @JsonProperty("violationDetail")
    @Field("ViolationDetail")
    private List<ViolationDetail> violationDetails;
}