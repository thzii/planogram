package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

class PlanogramEntityMappingTest {

    @Test
    void planogramMapsCanonicalStoreOwnedSchema() {
        assertEquals(BaseEntity.class, Planogram.class.getSuperclass());
        Table table = Planogram.class.getAnnotation(Table.class);
        assertEquals("planogram", table.name());
        assertArrayEquals(new String[]{"StoreID", "Code"}, table.uniqueConstraints()[0].columnNames());
        assertColumn(Planogram.class, "planogramId", "PlanogramID", false, 64);
        assertRelation(Planogram.class, "store", "StoreID");
        assertColumn(Planogram.class, "code", "Code", false, 100);
        assertColumn(Planogram.class, "name", "Name", false, 255);
        assertEquals("TEXT", field(Planogram.class, "description").getAnnotation(Column.class).columnDefinition());
        assertColumn(Planogram.class, "zoneCode", "ZoneCode", true, 100);
        assertColumn(Planogram.class, "zoneName", "ZoneName", true, 150);
        assertColumn(Planogram.class, "validFrom", "ValidFrom", false, 255);
        assertColumn(Planogram.class, "validTo", "ValidTo", true, 255);
        assertColumn(Planogram.class, "status", "Status", false, 20);
        assertColumn(Planogram.class, "createdBy", "CreatedBy", false, 64);
        assertColumn(Planogram.class, "updatedBy", "UpdatedBy", true, 64);
        for (String legacy : new String[]{"orgId", "brandId", "rowCount", "columnCount"}) {
            assertThrows(NoSuchFieldException.class, () -> Planogram.class.getDeclaredField(legacy));
        }
    }

    @Test
    void planogramProductMapsOneRowPerBlockWithoutProductUniquenessOrCascade() {
        assertEquals(BaseEntity.class, PlanogramProduct.class.getSuperclass());
        Table table = PlanogramProduct.class.getAnnotation(Table.class);
        assertEquals("planogram_product", table.name());
        assertEquals(0, table.uniqueConstraints().length);
        assertColumn(PlanogramProduct.class, "planogramProductId", "PlanogramProductID", false, 64);
        assertRelation(PlanogramProduct.class, "planogram", "PlanogramID");
        assertRelation(PlanogramProduct.class, "product", "ProductID");
        assertColumn(PlanogramProduct.class, "expectedQuantity", "ExpectedQuantity", false, 255);
        assertColumn(PlanogramProduct.class, "expectedRow", "ExpectedRow", true, 255);
        assertColumn(PlanogramProduct.class, "expectedOrder", "ExpectedOrder", true, 255);
        assertColumn(PlanogramProduct.class, "expectedPosition", "ExpectedPosition", true, 150);
        assertColumn(PlanogramProduct.class, "createdBy", "CreatedBy", true, 64);
        assertColumn(PlanogramProduct.class, "updatedBy", "UpdatedBy", true, 64);
        assertThrows(NoSuchFieldException.class, () -> PlanogramProduct.class.getDeclaredField("planogramId"));
        assertThrows(NoSuchFieldException.class, () -> PlanogramProduct.class.getDeclaredField("productId"));
    }

    private static void assertRelation(Class<?> owner, String fieldName, String columnName) {
        Field field = field(owner, fieldName);
        ManyToOne relation = field.getAnnotation(ManyToOne.class);
        assertNotNull(relation);
        assertEquals(0, relation.cascade().length);
        assertEquals(columnName, field.getAnnotation(JoinColumn.class).name());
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
