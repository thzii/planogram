package com.planogram.planogrambackend.product.dto.request;

import lombok.Data;

import java.util.List;

@Data
public class ProductRequest {

    private String skuCode;

    private String itemCode;

    private String productName;

    private String brandId;

    private String categoryId;

    private String subCategoryId;

    private String referenceImageUrl;

    // Null preserves references on update; an explicit empty list is rejected.
    private List<String> referenceImageUrls;

    private Boolean isActive;
}
