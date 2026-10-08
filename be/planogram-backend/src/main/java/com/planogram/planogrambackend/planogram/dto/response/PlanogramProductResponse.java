package com.planogram.planogrambackend.planogram.dto.response;

import com.planogram.planogrambackend.product.dto.response.ProductReferenceImageResponse;
import lombok.Data;

import java.util.List;

@Data
public class PlanogramProductResponse {

    private String planogramProductId;

    private String productId;

    private String skuCode;

    private String itemCode;

    private String productName;

    private String brandId;

    private String brandName;

    private String categoryId;

    private String categoryName;

    private String subCategoryId;

    private String subCategoryName;

    private String referenceImageUrl;

    private List<ProductReferenceImageResponse> referenceImages;

    private Boolean isActive;

    private Integer expectedQuantity;

    private Integer expectedRow;

    private Integer expectedOrder;

    private String expectedPosition;
}
