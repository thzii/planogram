package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ProductReferenceImagePolicy {
    public static final int MAX_REFERENCE_IMAGES = 8;
    public static final int MAX_URL_CHARACTERS = 1000;

    private ProductReferenceImagePolicy() {}

    /** Null means no reference change. Blank legacy input also never clears references. */
    public static List<String> normalizeAndValidate(ProductRequest request) {
        List<String> supplied = request.getReferenceImageUrls();
        String legacy = trimToNull(request.getReferenceImageUrl());
        if (supplied == null && legacy == null) {
            return null;
        }
        if (supplied != null && supplied.isEmpty()) {
            throw new IllegalArgumentException("An empty reference list cannot clear product references");
        }

        Set<String> urls = new LinkedHashSet<>();
        if (supplied != null) {
            for (String value : supplied) {
                String url = trimToNull(value);
                if (url == null) {
                    throw new IllegalArgumentException("Reference image URLs must not be blank");
                }
                urls.add(url);
            }
        }
        // An explicit list is the complete replacement set; a legacy primary must belong to it.
        if (supplied != null && legacy != null && !urls.contains(legacy)) {
            throw new IllegalArgumentException("referenceImageUrl must be included in referenceImageUrls");
        }
        if (supplied == null && legacy != null) {
            urls.add(legacy);
        }
        if (urls.size() > MAX_REFERENCE_IMAGES) {
            throw new IllegalArgumentException("At most 8 unique reference images are allowed");
        }
        for (String url : urls) {
            com.planogram.planogrambackend.media.service.MediaAccess.requireOwnedUrl(url);
            if (url.codePointCount(0, url.length()) > MAX_URL_CHARACTERS) {
                throw new IllegalArgumentException("Reference image URLs must fit the 1000-character column");
            }
        }
        return new ArrayList<>(urls);
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
