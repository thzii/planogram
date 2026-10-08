package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProductReferenceImageResponseMapperTest {
    private final ProductReferenceImageResponseMapper mapper = new ProductReferenceImageResponseMapper();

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
