package com.planogram.planogrambackend.product.dto.response;

import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ProductImageResponse {
    private String productImageId;
    private String productId;
    private String imageUrl;
    private String objectKey;
    private String originalFileName;
    private String mimeType;
    private Long fileSizeBytes;
    private ProductImageStatus status;
    private boolean thumbnail;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
}
