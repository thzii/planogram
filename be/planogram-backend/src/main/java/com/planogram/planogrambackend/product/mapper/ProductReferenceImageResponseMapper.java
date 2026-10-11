package com.planogram.planogrambackend.product.mapper;

import com.planogram.planogrambackend.product.dto.response.ProductReferenceImageResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.service.ProductReferenceImagePolicy;
import org.springframework.stereotype.Component;

import java.util.List;

/** Compatibility mapper backed by canonical product_image records. */
@Component
public class ProductReferenceImageResponseMapper {

    public List<ProductReferenceImageResponse> toResponses(Product product) {
        List<ProductReferenceImageResponse> images = product.getImages().stream()
                .filter(image -> image.getStatus() == ProductImageStatus.ACTIVE)
                .map(image -> new ProductReferenceImageResponse(
                        image.getProductImageId(), image.getImageUrl()))
                .toList();
        if (!product.getImages().isEmpty()) return images;
        String thumbnailUrl = primaryUrl(product);
        return thumbnailUrl == null
                ? List.of()
                : List.of(new ProductReferenceImageResponse(null, thumbnailUrl));
    }

    public String primaryUrl(Product product) {
        return ProductReferenceImagePolicy.trimToNull(product.getThumbnailUrl());
    }
}
