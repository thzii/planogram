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
public class MediaAsset {
    @JsonProperty("originalImageUrl")
    @Field("OriginalImageUrl")
    private String originalImageUrl;

    @JsonProperty("resultImageUrl")
    @Field("ResultImageUrl")
    private String resultImageUrl;

    @JsonProperty("fileSize")
    @Field("FileSize")
    private Long fileSize;

    @JsonProperty("imageWidth")
    @Field("ImageWidth")
    private Integer imageWidth;

    @JsonProperty("imageHeight")
    @Field("ImageHeight")
    private Integer imageHeight;

    @JsonProperty("qualityWarnings")
    @Field("QualityWarnings")
    private List<String> qualityWarnings;
}