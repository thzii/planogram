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
public class BrandSummary {
    @JsonProperty("brandName")
    @Field("BrandName")
    private String brandName;

    @JsonProperty("totalFacing")
    @Field("TotalFacing")
    private Integer totalFacing;

    @JsonProperty("byCategory")
    @Field("ByCategory")
    private List<CategoryFacing> byCategory;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryFacing {
        @JsonProperty("categoryName")
        @Field("CategoryName")
        private String categoryName;

        @JsonProperty("facingCount")
        @Field("FacingCount")
        private Integer facingCount;
    }
}