package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductReferenceImagePolicyTest {

    @Test
    void acceptsThreeFiveAndEightUniqueImages() {
        for (int count : List.of(3, 5, 8)) {
            ProductRequest request = requestWithImages(count);

            assertEquals(
                    count,
                    ProductReferenceImagePolicy.normalizeAndValidate(request).size()
            );
        }
    }

    @Test
    void rejectsZeroOneTwoAndMoreThanEightImages() {
        for (int count : List.of(0, 1, 2, 9)) {
            ProductRequest request = requestWithImages(count);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> ProductReferenceImagePolicy.normalizeAndValidate(request)
            );
        }
    }

    @Test
    void trimsAndDeduplicatesNewAndLegacyUrls() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrls(List.of(" image-1 ", "image-2", "image-1"));
        request.setReferenceImageUrl("image-3");

        assertEquals(
                List.of("image-1", "image-2", "image-3"),
                ProductReferenceImagePolicy.normalizeAndValidate(request)
        );
    }

    private ProductRequest requestWithImages(int count) {
        ProductRequest request = new ProductRequest();
        List<String> urls = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            urls.add("https://cdn.example/reference-" + index + ".jpg");
        }
        request.setReferenceImageUrls(urls);
        return request;
    }
}
