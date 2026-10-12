package com.planogram.planogrambackend.competitor.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Legacy API compatibility model; competitor data is no longer relational. */
@Deprecated(forRemoval = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CompetitorProduct {
    private String competitorProductId;
    private String skuCode;
    private String itemCode;
    private String brandName;
    private String categoryName;
    private String subCategoryName;
    private String productName;
    private String referenceImageUrl;
    private Boolean isActive = true;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
