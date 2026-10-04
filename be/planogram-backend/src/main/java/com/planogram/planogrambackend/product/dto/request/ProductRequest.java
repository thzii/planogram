package com.planogram.planogrambackend.product.dto.request;

import lombok.Data;

@Data
public class ProductRequest {

    private String skuCode;

    private String itemCode;

    private String productName;

    private String brandId;

    private String categoryId;

    private String subCategoryId;

    private String referenceImageUrl;

    private Boolean isActive;
}