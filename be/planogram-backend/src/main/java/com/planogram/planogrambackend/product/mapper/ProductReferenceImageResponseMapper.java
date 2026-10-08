package com.planogram.planogrambackend.product.mapper;

import com.planogram.planogrambackend.product.dto.response.ProductReferenceImageResponse;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductReferenceImage;
import com.planogram.planogrambackend.product.service.ProductReferenceImagePolicy;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class ProductReferenceImageResponseMapper {
    public List<ProductReferenceImageResponse> toResponses(Product product) {
        Map<String, ProductReferenceImageResponse> byUrl = new LinkedHashMap<>();
        if (product.getReferenceImages() != null) {
            product.getReferenceImages().stream()
                    .filter(image -> belongsTo(image, product))
                    .sorted(Comparator.comparing(ProductReferenceImage::getCreatedAt,
                                    Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(ProductReferenceImage::getReferenceImageId,
                                    Comparator.nullsLast(Comparator.naturalOrder())))
                    .forEach(image -> {
                        String url = ProductReferenceImagePolicy.trimToNull(image.getImageUrl());
                        if (url != null) {
                            byUrl.putIfAbsent(url, new ProductReferenceImageResponse(image.getReferenceImageId(), url));
                        }
                    });
        }
        List<ProductReferenceImageResponse> result = new ArrayList<>();
        String legacy = ProductReferenceImagePolicy.trimToNull(product.getReferenceImageUrl());
        if (legacy != null) {
            ProductReferenceImageResponse primary = byUrl.remove(legacy);
            result.add(primary != null ? primary : new ProductReferenceImageResponse(null, legacy));
        }
        result.addAll(byUrl.values());
        return result;
    }

    public String primaryUrl(Product product) {
        List<ProductReferenceImageResponse> references = toResponses(product);
        return references.isEmpty() ? null : references.getFirst().getImageUrl();
    }

    private boolean belongsTo(ProductReferenceImage image, Product product) {
        return image != null && image.getProduct() != null
                && Objects.equals(image.getOrgId(), product.getOrgId())
                && Objects.equals(image.getProduct().getProductId(), product.getProductId());
    }
}
