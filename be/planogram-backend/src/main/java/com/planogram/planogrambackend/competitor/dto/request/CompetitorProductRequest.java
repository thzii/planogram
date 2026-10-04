package com.planogram.planogrambackend.competitor.dto.request;

import lombok.Data;

@Data
public class CompetitorProductRequest {

    private String skuCode;

    private String itemCode;

    private String brandName;

    private String categoryName;

    private String subCategoryName;

    private String productName;

    private String referenceImageUrl;

    private Boolean isActive;
}