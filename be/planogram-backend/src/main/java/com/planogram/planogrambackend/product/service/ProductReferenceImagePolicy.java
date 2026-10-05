package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ProductReferenceImagePolicy {

    public static final int MIN_REFERENCE_IMAGES = 3;
    public static final int MAX_REFERENCE_IMAGES = 8;

    private ProductReferenceImagePolicy() {
    }

    public static List<String> normalize(ProductRequest request) {
        Set<String> uniqueUrls = new LinkedHashSet<>();

        if (request.getReferenceImageUrls() != null) {
            request.getReferenceImageUrls().stream()
                    .map(ProductReferenceImagePolicy::trimToNull)
                    .filter(url -> url != null)
                    .forEach(uniqueUrls::add);
        }

        String legacyUrl = trimToNull(request.getReferenceImageUrl());
        if (legacyUrl != null) {
            uniqueUrls.add(legacyUrl);
        }

        return new ArrayList<>(uniqueUrls);
    }

    public static List<String> normalizeAndValidate(ProductRequest request) {
        List<String> urls = normalize(request);
        if (urls.size() < MIN_REFERENCE_IMAGES || urls.size() > MAX_REFERENCE_IMAGES) {
            throw new IllegalArgumentException(
                    "Product requires between "
                            + MIN_REFERENCE_IMAGES
                            + " and "
                            + MAX_REFERENCE_IMAGES
                            + " unique reference images"
            );
        }
        return urls;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
