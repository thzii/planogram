package com.planogram.planogrambackend.product.dto.request;

import lombok.Data;

import java.util.List;

@Data
public class ProductRequest {

    private String skuCode;

    /** @deprecated Item_Code is not part of the canonical schema. */
    @Deprecated
    private String itemCode;

    private String productName;

    private String brandId;

    private String categoryId;

    /** @deprecated SubCategory is not part of the canonical schema. */
    @Deprecated
    private String subCategoryId;

    private String barcode;

    private String description;

    private String thumbnailUrl;

    private String thumbnailObjectKey;

    /** Compatibility alias for thumbnailUrl until product_image is implemented. */
    private String referenceImageUrl;

    /** Compatibility input; only one URL can be persisted before P0-002B2. */
    private List<String> referenceImageUrls;

    private Boolean isActive;
}
