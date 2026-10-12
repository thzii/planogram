package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Compatibility policy until product_image is implemented in P0-002B2. */
public final class ProductReferenceImagePolicy {
    public static final int MAX_URL_CHARACTERS = 2048;

    private ProductReferenceImagePolicy() {}

    /** Null preserves the thumbnail on update; one URL maps to Product.ThumbnailURL. */
    public static List<String> normalizeAndValidate(ProductRequest request) {
        if (request == null) return null;

        List<String> supplied = request.getReferenceImageUrls();
        if (supplied != null && supplied.isEmpty()) {
            throw new IllegalArgumentException("An empty reference list cannot clear the thumbnail");
        }

        Set<String> urls = new LinkedHashSet<>();
        add(urls, request.getThumbnailUrl());
        add(urls, request.getReferenceImageUrl());
        if (supplied != null) {
            for (String value : supplied) {
                String normalized = trimToNull(value);
                if (normalized == null) {
                    throw new IllegalArgumentException("Reference image URLs must not be blank");
                }
                urls.add(normalized);
            }
        }

        if (urls.isEmpty()) return null;
        if (urls.size() > 1) {
            throw new IllegalArgumentException(
                    "Multiple product images require P0-002B2 product_image support");
        }

        String url = urls.iterator().next();
        com.planogram.planogrambackend.media.service.MediaAccess.requireOwnedUrl(url);
        if (url.codePointCount(0, url.length()) > MAX_URL_CHARACTERS) {
            throw new IllegalArgumentException("Thumbnail URL must fit the 2048-character column");
        }
        return List.of(url);
    }

    private static void add(Set<String> urls, String value) {
        String normalized = trimToNull(value);
        if (normalized != null) urls.add(normalized);
    }

    public static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
