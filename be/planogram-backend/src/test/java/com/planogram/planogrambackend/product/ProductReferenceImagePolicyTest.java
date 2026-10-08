package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.service.ProductReferenceImagePolicy;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProductReferenceImagePolicyTest {

    @Test
    void omittedImagePreservesThumbnailOnUpdate() {
        assertNull(ProductReferenceImagePolicy.normalizeAndValidate(new ProductRequest()));
    }

    @Test
    void canonicalAndLegacyAliasesCanSpecifyTheSameThumbnail() {
        ProductRequest request = new ProductRequest();
        request.setThumbnailUrl(" https://example/a ");
        request.setReferenceImageUrl("https://example/a");
        request.setReferenceImageUrls(List.of("https://example/a"));
        assertEquals(List.of("https://example/a"),
                ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test
    void conflictingOrMultipleImagesAreRejectedWithoutFakePersistence() {
        ProductRequest request = new ProductRequest();
        request.setThumbnailUrl("https://example/a");
        request.setReferenceImageUrl("https://example/b");
        assertThrows(IllegalArgumentException.class,
                () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
        request.setThumbnailUrl(null);
        request.setReferenceImageUrl(null);
        request.setReferenceImageUrls(List.of("https://example/a", "https://example/b"));
        assertThrows(IllegalArgumentException.class,
                () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test
    void capacityMatchesCanonicalThumbnailColumn() {
        ProductRequest request = new ProductRequest();
        request.setThumbnailUrl("a".repeat(2048));
        assertEquals(2048, ProductReferenceImagePolicy.normalizeAndValidate(request).getFirst().length());
        request.setThumbnailUrl("a".repeat(2049));
        assertThrows(IllegalArgumentException.class,
                () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
    }
}
