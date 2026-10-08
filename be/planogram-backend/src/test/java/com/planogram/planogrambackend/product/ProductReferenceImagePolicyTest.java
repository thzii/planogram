package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.service.ProductReferenceImagePolicy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ProductReferenceImagePolicyTest {
    @Test void omittedOrBlankLegacyInputDoesNotRequestDeletion() {
        ProductRequest request = new ProductRequest();
        assertNull(ProductReferenceImagePolicy.normalizeAndValidate(request));
        request.setReferenceImageUrl(" \t ");
        assertNull(ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test void trimsAndDeduplicatesExactUrlsAcrossBothInputs() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrls(List.of(" https://example/a ", "https://example/a", "https://example/A"));
        request.setReferenceImageUrl(" https://example/a ");
        assertEquals(List.of("https://example/a", "https://example/A"),
                ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test void oneAndTwoReferencesAreAcceptedWithoutThreeImageMinimum() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrl(" https://example/a ");
        assertEquals(List.of("https://example/a"), ProductReferenceImagePolicy.normalizeAndValidate(request));
        request.setReferenceImageUrls(List.of("https://example/a", "https://example/b"));
        assertEquals(2, ProductReferenceImagePolicy.normalizeAndValidate(request).size());
    }

    @Test void maximumAppliesAfterDeduplication() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrls(IntStream.range(0, 8).mapToObj(i -> "https://example/" + i).toList());
        request.setReferenceImageUrl(" https://example/0 ");
        assertEquals(8, ProductReferenceImagePolicy.normalizeAndValidate(request).size());
        request.setReferenceImageUrls(IntStream.range(0, 9).mapToObj(i -> "https://example/" + i).toList());
        assertThrows(IllegalArgumentException.class, () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test void explicitReplacementCannotSilentlyAppendLegacyUrlOutsideTheList() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrls(List.of("https://example/new"));
        request.setReferenceImageUrl("https://example/old");
        assertThrows(IllegalArgumentException.class, () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test void emptyOrInvalidExplicitListCannotBecomeDeleteAll() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrls(List.of());
        assertThrows(IllegalArgumentException.class, () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
        request.setReferenceImageUrls(List.of(" "));
        assertThrows(IllegalArgumentException.class, () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
    }

    @Test void urlCapacityMatchesActualLegacyColumnIncludingUnicodeCharacters() {
        ProductRequest request = new ProductRequest();
        request.setReferenceImageUrl("a".repeat(1000));
        assertEquals(1000, ProductReferenceImagePolicy.normalizeAndValidate(request).getFirst().length());
        request.setReferenceImageUrl("a".repeat(1001));
        assertThrows(IllegalArgumentException.class, () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
        request.setReferenceImageUrl("\uD83D\uDE00".repeat(1000));
        assertEquals(1, ProductReferenceImagePolicy.normalizeAndValidate(request).size());
    }
}
