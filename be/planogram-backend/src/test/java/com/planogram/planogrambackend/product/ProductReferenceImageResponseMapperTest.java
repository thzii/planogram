package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductReferenceImage;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProductReferenceImageResponseMapperTest {
    private final ProductReferenceImageResponseMapper mapper = new ProductReferenceImageResponseMapper();

    @Test void legacyProductWithoutReferencesIsReadable() {
        Product product = product();
        assertEquals(List.of(), mapper.toResponses(product));
        assertNull(mapper.primaryUrl(product));
    }

    @Test void legacySingleUrlIsExposedWithoutInventingAnIdentity() {
        Product product = product();
        product.setReferenceImageUrl(" https://example/legacy ");
        assertEquals("https://example/legacy", mapper.primaryUrl(product));
        assertEquals(1, mapper.toResponses(product).size());
        assertNull(mapper.toResponses(product).getFirst().getReferenceImageId());
    }

    @Test void existingPrimaryWinsOverCreationOrderAndReturnsItsStableId() {
        Product product = product();
        product.setReferenceImageUrl("https://example/primary");
        add(product, "id-old", "https://example/old", 1);
        add(product, "id-primary", "https://example/primary", 2);
        assertEquals("https://example/primary", mapper.primaryUrl(product));
        assertEquals("id-primary", mapper.toResponses(product).getFirst().getReferenceImageId());
        Collections.reverse(product.getReferenceImages());
        assertEquals("id-primary", mapper.toResponses(product).getFirst().getReferenceImageId());
    }

    @Test void fallbackOrderIsStableRegardlessOfCollectionIterationOrder() {
        Product product = product();
        add(product, "id-b", "https://example/b", 1);
        add(product, "id-a", "https://example/a", 1);
        var before = mapper.toResponses(product);
        Collections.reverse(product.getReferenceImages());
        assertEquals(before, mapper.toResponses(product));
        assertEquals("https://example/a", mapper.primaryUrl(product));
    }

    @Test void duplicateLegacyAndStoredUrlsAppearOnlyOnce() {
        Product product = product();
        product.setReferenceImageUrl(" https://example/a ");
        add(product, "id-a", "https://example/a", 1);
        add(product, "id-duplicate", " https://example/a ", 2);
        assertEquals(1, mapper.toResponses(product).size());
        assertEquals("id-a", mapper.toResponses(product).getFirst().getReferenceImageId());
    }

    @Test void mismatchedOrganizationOrProductReferencesAreNeverExposed() {
        Product product = product();
        add(product, "id-a", "https://example/a", 1).setOrgId("org-b");
        Product otherProduct = product();
        otherProduct.setProductId("other");
        add(product, "id-b", "https://example/b", 2).setProduct(otherProduct);
        assertTrue(mapper.toResponses(product).isEmpty());
    }

    private Product product() {
        Product product = new Product();
        product.setProductId("product");
        product.setOrgId("org-a");
        product.setReferenceImages(new ArrayList<>());
        return product;
    }

    private ProductReferenceImage add(Product product, String id, String url, int second) {
        ProductReferenceImage image = new ProductReferenceImage();
        image.setReferenceImageId(id);
        image.setProduct(product);
        image.setOrgId(product.getOrgId());
        image.setImageUrl(url);
        image.setCreatedAt(LocalDateTime.of(2026, 10, 6, 0, 0, second));
        product.getReferenceImages().add(image);
        return image;
    }
}
