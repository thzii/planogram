package com.planogram.planogrambackend.product.mapper;

import com.planogram.planogrambackend.product.dto.response.ProductReferenceImageResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.service.ProductReferenceImagePolicy;
import org.springframework.stereotype.Component;

import java.util.List;

/** Compatibility mapper backed only by the persisted Product.ThumbnailURL. */
@Component
public class ProductReferenceImageResponseMapper {

    public List<ProductReferenceImageResponse> toResponses(Product product) {
        String thumbnailUrl = primaryUrl(product);
        return thumbnailUrl == null
                ? List.of()
                : List.of(new ProductReferenceImageResponse(null, thumbnailUrl));
    }

    public String primaryUrl(Product product) {
        return ProductReferenceImagePolicy.trimToNull(product.getThumbnailUrl());
    }
}
