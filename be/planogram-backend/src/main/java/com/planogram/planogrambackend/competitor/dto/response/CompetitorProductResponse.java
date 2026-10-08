package com.planogram.planogrambackend.competitor.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CompetitorProductResponse {

    private String competitorProductId;

    private String skuCode;

    private String itemCode;

    private String brandName;

    private String categoryName;

    private String subCategoryName;

    private String productName;

    private String referenceImageUrl;

    private Boolean isActive;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Boolean assignedToOrganization;
}