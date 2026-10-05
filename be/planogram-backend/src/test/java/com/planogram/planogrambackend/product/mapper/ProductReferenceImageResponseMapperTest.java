package com.planogram.planogrambackend.product.mapper;

import com.planogram.planogrambackend.product.dto.response.ProductReferenceImageResponse;
import com.planogram.planogrambackend.product.entity.Product;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ProductReferenceImageResponseMapperTest {

    private final ProductReferenceImageResponseMapper mapper =
            new ProductReferenceImageResponseMapper();

    @Test
    void mapsLegacySingleImageWhenReferenceCollectionIsEmpty() {
        Product product = new Product();
        product.setReferenceImageUrl(" https://cdn.example/legacy.jpg ");

        List<ProductReferenceImageResponse> references = mapper.toResponses(product);

        assertEquals(1, references.size());
        assertNull(references.getFirst().getReferenceImageId());
        assertEquals("https://cdn.example/legacy.jpg", references.getFirst().getImageUrl());
        assertEquals("https://cdn.example/legacy.jpg", mapper.primaryUrl(product));
    }
}
