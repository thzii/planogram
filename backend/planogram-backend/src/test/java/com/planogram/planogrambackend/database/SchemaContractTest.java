package com.planogram.planogrambackend.database;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaContractTest {

    private static final Path SCHEMA = Path.of("database", "schema.sql");
    private static final Path APPLICATION_CONFIG = Path.of(
            "src", "main", "resources", "application.yaml"
    );

    private static final Set<String> EXPECTED_TABLES = Set.of(
            "organization",
            "store",
            "user",
            "user_store",
            "brand",
            "category",
            "product",
            "product_image",
            "product_image_embedding",
            "planogram",
            "planogram_product",
            "user_session",
            "password_reset_token",
            "organization_registration"
    );

    @Test
    void canonicalSchemaContainsExactlyTheApprovedTables() throws IOException {
        String schema = Files.readString(SCHEMA);
        var matcher = Pattern.compile(
                "(?im)^CREATE\\s+TABLE\\s+`?([a-z_]+)`?\\s*\\("
        ).matcher(schema);
        Set<String> actual = new LinkedHashSet<>();
        while (matcher.find()) {
            actual.add(matcher.group(1).toLowerCase());
        }

        assertEquals(EXPECTED_TABLES, actual);
        assertFalse(actual.contains("organization_store"));
        assertFalse(actual.contains("subcategory"));
        assertFalse(actual.contains("competitor_product"));
        assertFalse(actual.contains("organization_usage"));
    }

    @Test
    void schemaPreservesTheNewOwnershipAndMediaContracts() throws IOException {
        String schema = Files.readString(SCHEMA);

        assertTableContains(schema, "store", "OrgID");
        assertTableContains(schema, "user", "OrgID");
        assertTableContains(schema, "product", "OrgID");
        assertTableContains(schema, "user_store", "UserID", "StoreID");
        assertTableContains(schema, "product_image", "ProductImageID", "ProductID", "ImageURL", "ObjectKey",
                "OriginalFileName", "MimeType", "FileSizeBytes", "Status", "CreatedAt", "CreatedBy",
                "UpdatedAt", "UpdatedBy");
        assertTableContains(schema, "product_image_embedding",
                "EmbeddingID", "ProductImageID", "ModelName", "ModelVersion", "EmbeddingType",
                "VectorDimension", "EmbeddingData", "VectorRef", "PreprocessingVersion", "Status",
                "CreatedAt", "CreatedBy", "uq_image_model_embedding");
        assertTableContains(schema, "planogram",
                "PlanogramID", "StoreID", "Code", "Name", "Description", "ZoneCode", "ZoneName",
                "ValidFrom", "ValidTo", "Status", "CreatedAt", "CreatedBy", "UpdatedAt", "UpdatedBy",
                "uq_planogram_store_code");
        assertTableContains(schema, "planogram_product",
                "PlanogramProductID", "PlanogramID", "ProductID", "ExpectedQuantity", "ExpectedRow",
                "ExpectedOrder", "ExpectedPosition", "CreatedAt", "CreatedBy", "UpdatedAt", "UpdatedBy");
        assertTableContains(schema, "user_session", "RefreshTokenHash", "ExpiresAt", "RevokedAt");

        assertTableDoesNotContain(schema, "brand", "OrgID");
        assertTableDoesNotContain(schema, "category", "OrgID");
        assertTableDoesNotContain(schema, "planogram", "OrgID", "BrandID");
        assertTableDoesNotContain(schema, "product_image", "OrgID");
        assertTableDoesNotContain(schema, "product_image_embedding", "OrgID", "UpdatedAt", "UpdatedBy");
    }

    @Test
    void hibernateValidatesButNeverMutatesTheCanonicalSchema() throws IOException {
        String config = Files.readString(APPLICATION_CONFIG);

        assertTrue(Pattern.compile("(?m)^\\s*ddl-auto:\\s*validate\\s*$").matcher(config).find());
        assertFalse(Pattern.compile("(?m)^\\s*ddl-auto:\\s*(update|create|create-drop)\\s*$")
                .matcher(config).find());
    }

    private static void assertTableContains(String schema, String table, String... columns) {
        String definition = tableDefinition(schema, table);
        for (String column : columns) {
            assertTrue(Pattern.compile("(?i)\\b" + Pattern.quote(column) + "\\b")
                    .matcher(definition).find(), table + " must contain " + column);
        }
    }

    private static void assertTableDoesNotContain(String schema, String table, String... columns) {
        String definition = tableDefinition(schema, table);
        for (String column : columns) {
            assertFalse(Pattern.compile("(?i)\\b" + Pattern.quote(column) + "\\b")
                    .matcher(definition).find(), table + " must not contain " + column);
        }
    }

    private static String tableDefinition(String schema, String table) {
        var matcher = Pattern.compile(
                "(?is)CREATE\\s+TABLE\\s+`?" + Pattern.quote(table)
                        + "`?\\s*\\((.*?)\\)\\s*ENGINE="
        ).matcher(schema);
        assertTrue(matcher.find(), "Missing table definition: " + table);
        return matcher.group(1);
    }
}
