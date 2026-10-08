package com.planogram.planogrambackend.competitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "COMPETITOR_PRODUCT")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CompetitorProduct {

    @Id
    @Column(
            name = "CompetitorProductID",
            length = 36,
            nullable = false
    )
    private String competitorProductId;

    @Column(
            name = "SKUCode",
            length = 100,
            nullable = false,
            unique = true
    )
    private String skuCode;

    @Column(
            name = "ItemCode",
            length = 100
    )
    private String itemCode;

    @Column(
            name = "BrandName",
            length = 255,
            nullable = false
    )
    private String brandName;

    @Column(
            name = "CategoryName",
            length = 255
    )
    private String categoryName;

    @Column(
            name = "SubCategoryName",
            length = 255
    )
    private String subCategoryName;

    @Column(
            name = "ProductName",
            length = 255,
            nullable = false
    )
    private String productName;

    @Column(
            name = "ReferenceImageURL",
            length = 1000
    )
    private String referenceImageUrl;

    @Column(
            name = "IsActive",
            nullable = false
    )
    private Boolean isActive = true;

    @Column(
            name = "CreatedAt",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    @Column(
            name = "UpdatedAt",
            nullable = false
    )
    private LocalDateTime updatedAt;
}