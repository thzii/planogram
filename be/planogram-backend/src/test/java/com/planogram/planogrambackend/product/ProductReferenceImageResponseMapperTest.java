package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProductReferenceImageResponseMapperTest {
    private final ProductReferenceImageResponseMapper mapper = new ProductReferenceImageResponseMapper();

    @Test
    void canonicalActiveImagesReplaceTheThumbnailOnlyFallback() {
        Product product = new Product();
        product.setThumbnailUrl("https://example/thumbnail");
        ProductImage first = new ProductImage();
        first.setProductImageId("first");
        first.setImageUrl("https://example/first");
        first.setStatus(ProductImageStatus.ACTIVE);
        ProductImage inactive = new ProductImage();
        inactive.setProductImageId("inactive");
        inactive.setImageUrl("https://example/inactive");
        inactive.setStatus(ProductImageStatus.INACTIVE);
        product.getImages().addAll(java.util.List.of(first, inactive));

        var result = mapper.toResponses(product);

        assertEquals(1, result.size());
        assertEquals("first", result.getFirst().getReferenceImageId());
        assertEquals("https://example/first", result.getFirst().getImageUrl());
    }

    @Test
    void inactiveCanonicalImagesDoNotFallBackToAStaleThumbnail() {
        Product product = new Product();
        product.setThumbnailUrl("https://example/stale");
        ProductImage inactive = new ProductImage();
        inactive.setProductImageId("inactive");
        inactive.setImageUrl("https://example/inactive");
        inactive.setStatus(ProductImageStatus.INACTIVE);
        product.getImages().add(inactive);

        assertTrue(mapper.toResponses(product).isEmpty());
    }

    @Test
    void missingThumbnailProducesNoCompatibilityImage() {
        Product product = new Product();
        assertNull(mapper.primaryUrl(product));
        assertTrue(mapper.toResponses(product).isEmpty());
    }

    @Test
    void persistedThumbnailIsExposedWithoutInventingImageIdentity() {
        Product product = new Product();
        product.setThumbnailUrl(" https://example/thumbnail ");
        assertEquals("https://example/thumbnail", mapper.primaryUrl(product));
        assertEquals(1, mapper.toResponses(product).size());
        assertNull(mapper.toResponses(product).getFirst().getReferenceImageId());
        assertEquals("https://example/thumbnail", mapper.toResponses(product).getFirst().getImageUrl());
    }
}
