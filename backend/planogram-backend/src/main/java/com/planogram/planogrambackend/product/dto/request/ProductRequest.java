package com.planogram.planogrambackend.product.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ProductRequest {

    @NotBlank
    @Size(max = 150)
    private String skuCode;

    /** @deprecated Item_Code is not part of the canonical schema. */
    @Deprecated
    private String itemCode;

    @NotBlank
    @Size(max = 255)
    private String productName;

    @Size(max = 64)
    private String brandId;

    @Size(max = 64)
    private String categoryId;

    /** @deprecated SubCategory is not part of the canonical schema. */
    @Deprecated
    private String subCategoryId;

    @Size(max = 100)
    private String barcode;

    private String description;

    @Size(max = 2048)
    private String thumbnailUrl;

    @Size(max = 1024)
    private String thumbnailObjectKey;

    /** Compatibility alias for thumbnailUrl until product_image is implemented. */
    private String referenceImageUrl;

    /** Compatibility input; only one URL can be persisted before P0-002B2. */
    private List<String> referenceImageUrls;

    private Boolean isActive;
}
