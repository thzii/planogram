package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ProductImageEntityMappingTest {

    @Test
    void productImageMatchesCanonicalSchemaWithoutOrgId() {
        assertEquals(BaseEntity.class, ProductImage.class.getSuperclass());
        assertEquals("product_image", ProductImage.class.getAnnotation(Table.class).name());
        assertColumn(ProductImage.class, "productImageId", "ProductImageID", false, 64);
        assertEquals("ProductID", field(ProductImage.class, "product").getAnnotation(JoinColumn.class).name());
        assertColumn(ProductImage.class, "imageUrl", "ImageURL", false, 2048);
        assertColumn(ProductImage.class, "objectKey", "ObjectKey", false, 1024);
        assertColumn(ProductImage.class, "originalFileName", "OriginalFileName", true, 255);
        assertColumn(ProductImage.class, "mimeType", "MimeType", true, 100);
        assertColumn(ProductImage.class, "fileSizeBytes", "FileSizeBytes", true, 255);
        assertColumn(ProductImage.class, "status", "Status", false, 20);
        assertColumn(ProductImage.class, "createdBy", "CreatedBy", true, 64);
        assertColumn(ProductImage.class, "updatedBy", "UpdatedBy", true, 64);
        assertThrows(NoSuchFieldException.class, () -> ProductImage.class.getDeclaredField("orgId"));
    }

    @Test
    void embeddingMatchesCanonicalSchemaAndUniqueModelVersionTuple() {
        assertEquals(Object.class, ProductImageEmbedding.class.getSuperclass());
        Table table = ProductImageEmbedding.class.getAnnotation(Table.class);
        assertEquals("product_image_embedding", table.name());
        assertEquals(1, table.uniqueConstraints().length);
        assertArrayEquals(new String[]{"ProductImageID", "ModelName", "ModelVersion", "EmbeddingType", "PreprocessingVersion"},
                table.uniqueConstraints()[0].columnNames());
        assertColumn(ProductImageEmbedding.class, "embeddingId", "EmbeddingID", false, 64);
        assertEquals("ProductImageID", field(ProductImageEmbedding.class, "productImage").getAnnotation(JoinColumn.class).name());
        assertColumn(ProductImageEmbedding.class, "modelName", "ModelName", false, 150);
        assertColumn(ProductImageEmbedding.class, "modelVersion", "ModelVersion", false, 100);
        assertColumn(ProductImageEmbedding.class, "embeddingType", "EmbeddingType", false, 100);
        assertColumn(ProductImageEmbedding.class, "vectorDimension", "VectorDimension", false, 255);
        assertEquals("LONGTEXT", field(ProductImageEmbedding.class, "embeddingData")
                .getAnnotation(Column.class).columnDefinition());
        assertColumn(ProductImageEmbedding.class, "vectorRef", "VectorRef", true, 1024);
        assertColumn(ProductImageEmbedding.class, "preprocessingVersion", "PreprocessingVersion", false, 100);
        assertColumn(ProductImageEmbedding.class, "status", "Status", false, 20);
        assertColumn(ProductImageEmbedding.class, "createdAt", "CreatedAt", false, 255);
        assertColumn(ProductImageEmbedding.class, "createdBy", "CreatedBy", true, 64);
        assertThrows(NoSuchFieldException.class, () -> ProductImageEmbedding.class.getDeclaredField("orgId"));
        assertThrows(NoSuchFieldException.class, () -> ProductImageEmbedding.class.getDeclaredField("updatedAt"));
    }

    @Test
    void candidateQueryEnforcesOrganizationActivityStatusAndFullModelContract() {
        var method = Arrays.stream(ProductImageEmbeddingRepository.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("findRecognitionCandidates"))
                .findFirst().orElseThrow();
        String query = method.getAnnotation(Query.class).value();
        assertAll(
                () -> assertTrue(query.contains("product.orgId = :orgId")),
                () -> assertTrue(query.contains("product.isActive = true")),
                () -> assertTrue(query.contains("ProductImageStatus.ACTIVE")),
                () -> assertTrue(query.contains("ProductImageEmbeddingStatus.READY")),
                () -> assertTrue(query.contains("embedding.modelName = :modelName")),
                () -> assertTrue(query.contains("embedding.modelVersion = :modelVersion")),
                () -> assertTrue(query.contains("embedding.embeddingType = :embeddingType")),
                () -> assertTrue(query.contains("embedding.preprocessingVersion = :preprocessingVersion")),
                () -> assertTrue(query.contains("embedding.vectorDimension = :vectorDimension"))
        );
    }

    private static void assertColumn(Class<?> owner, String fieldName, String name, boolean nullable, int length) {
        Column column = field(owner, fieldName).getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals(name, column.name());
        assertEquals(nullable, column.nullable());
        assertEquals(length, column.length());
    }

    private static Field field(Class<?> owner, String name) {
        try {
            return owner.getDeclaredField(name);
        } catch (NoSuchFieldException exception) {
            throw new AssertionError("Missing field " + owner.getSimpleName() + "." + name, exception);
        }
    }
}
