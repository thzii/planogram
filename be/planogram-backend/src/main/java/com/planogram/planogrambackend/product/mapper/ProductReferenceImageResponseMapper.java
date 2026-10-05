package com.planogram.planogrambackend.product.mapper;

import com.planogram.planogrambackend.product.dto.response.ProductReferenceImageResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductReferenceImage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class ProductReferenceImageResponseMapper {

    public List<ProductReferenceImageResponse> toResponses(Product product) {
        List<ProductReferenceImageResponse> responses = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();

        if (product.getReferenceImages() != null) {
            for (ProductReferenceImage image : product.getReferenceImages()) {
                String imageUrl = trimToNull(image.getImageUrl());
                if (imageUrl != null && seenUrls.add(imageUrl)) {
                    responses.add(new ProductReferenceImageResponse(
                            image.getReferenceImageId(),
                            imageUrl
                    ));
                }
            }
        }

        String legacyUrl = trimToNull(product.getReferenceImageUrl());
        if (legacyUrl != null && seenUrls.add(legacyUrl)) {
            responses.add(new ProductReferenceImageResponse(null, legacyUrl));
        }

        return responses;
    }

    public String primaryUrl(Product product) {
        List<ProductReferenceImageResponse> references = toResponses(product);
        return references.isEmpty() ? null : references.getFirst().getImageUrl();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
