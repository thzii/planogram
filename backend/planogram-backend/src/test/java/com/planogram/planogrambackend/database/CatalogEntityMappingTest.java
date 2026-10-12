package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.common.entity.OrganizationOwnedEntity;
import com.planogram.planogrambackend.product.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CatalogEntityMappingTest {

    @Test
    void brandIsGlobalAndMatchesCanonicalSchema() {
        assertEquals(BaseEntity.class, Brand.class.getSuperclass());
        assertEquals("brand", Brand.class.getAnnotation(Table.class).name());
        assertColumn(Brand.class, "brandId", "BrandID", false, 64);
        assertColumn(Brand.class, "brandName", "BrandName", false, 255);
        assertTextColumn(Brand.class, "description", "Description");
        assertColumn(Brand.class, "isActive", "IsActive", false, 255);
        assertColumn(Brand.class, "createdBy", "CreatedBy", true, 64);
        assertColumn(Brand.class, "updatedBy", "UpdatedBy", true, 64);
        assertFalse(fields(Brand.class).contains("orgId"));
    }

    @Test
    void categoryIsGlobalAndMatchesCanonicalSchema() {
        assertEquals(BaseEntity.class, Category.class.getSuperclass());
        assertEquals("category", Category.class.getAnnotation(Table.class).name());
        assertColumn(Category.class, "categoryId", "CategoryID", false, 64);
        assertColumn(Category.class, "categoryName", "CategoryName", false, 255);
        assertTextColumn(Category.class, "description", "Description");
        assertColumn(Category.class, "isActive", "IsActive", false, 255);
        assertColumn(Category.class, "createdBy", "CreatedBy", true, 64);
        assertColumn(Category.class, "updatedBy", "UpdatedBy", true, 64);
        assertFalse(fields(Category.class).contains("orgId"));
    }

    @Test
    void productIsOrganizationOwnedAndContainsOnlyCanonicalColumns() {
        assertEquals(OrganizationOwnedEntity.class, Product.class.getSuperclass());
        Table table = Product.class.getAnnotation(Table.class);
        assertEquals("product", table.name());
        assertEquals(1, table.uniqueConstraints().length);
        assertArrayEquals(new String[]{"OrgID", "SKU_Code"},
                table.uniqueConstraints()[0].columnNames());
        assertColumn(Product.class, "productId", "ProductID", false, 64);
        assertColumn(Product.class, "skuCode", "SKU_Code", false, 150);
        assertColumn(Product.class, "productName", "ProductName", false, 255);
        assertColumn(Product.class, "barcode", "Barcode", true, 100);
        assertTextColumn(Product.class, "description", "Description");
        assertColumn(Product.class, "thumbnailUrl", "ThumbnailURL", true, 2048);
        assertColumn(Product.class, "thumbnailObjectKey", "ThumbnailObjectKey", true, 1024);
        assertColumn(Product.class, "createdBy", "CreatedBy", true, 64);
        assertColumn(Product.class, "updatedBy", "UpdatedBy", true, 64);
        assertEquals("BrandID", field(Product.class, "brand").getAnnotation(JoinColumn.class).name());
        assertEquals("CategoryID", field(Product.class, "category").getAnnotation(JoinColumn.class).name());
        Set<String> fields = fields(Product.class);
        for (String legacy : Set.of("itemCode", "subCategory", "referenceImageUrl", "referenceImages")) {
            assertFalse(fields.contains(legacy), "Legacy field remains mapped: " + legacy);
        }
    }

    private static Set<String> fields(Class<?> type) {
        return Arrays.stream(type.getDeclaredFields()).map(Field::getName).collect(Collectors.toSet());
    }

    private static void assertColumn(Class<?> owner, String fieldName, String name, boolean nullable, int length) {
        Column column = field(owner, fieldName).getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals(name, column.name());
        assertEquals(nullable, column.nullable());
        assertEquals(length, column.length());
    }

    private static void assertTextColumn(Class<?> owner, String fieldName, String name) {
        Column column = field(owner, fieldName).getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals(name, column.name());
        assertEquals("TEXT", column.columnDefinition());
    }

    private static Field field(Class<?> owner, String name) {
        try {
            return owner.getDeclaredField(name);
        } catch (NoSuchFieldException exception) {
            throw new AssertionError("Missing field " + owner.getSimpleName() + "." + name, exception);
        }
    }
}
