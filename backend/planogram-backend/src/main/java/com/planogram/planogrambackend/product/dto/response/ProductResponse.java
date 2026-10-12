package com.planogram.planogrambackend.product.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class ProductResponse {

    private String productId;

    private String skuCode;

    /** @deprecated Always null because Item_Code is not in the canonical schema. */
    @Deprecated
    private String itemCode;

    private String productName;

    private String brandId;

    private String brandName;

    private String categoryId;

    private String categoryName;

    /** @deprecated Always null because SubCategory is not in the canonical schema. */
    @Deprecated
    private String subCategoryId;

    /** @deprecated Always null because SubCategory is not in the canonical schema. */
    @Deprecated
    private String subCategoryName;

    private String barcode;

    private String description;

    private String thumbnailUrl;

    private String thumbnailObjectKey;

    /** Compatibility alias of thumbnailUrl. */
    private String referenceImageUrl;

    private List<ProductReferenceImageResponse> referenceImages;

    private Boolean isActive;
}
