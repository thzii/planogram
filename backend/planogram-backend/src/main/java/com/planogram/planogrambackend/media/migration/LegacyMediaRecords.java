package com.planogram.planogrambackend.media.migration;

import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import java.sql.*;
import java.util.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.set;

/** Narrow JDBC/Mongo operations, bypassing startup/ORM schema updates and whole-record saves. */
final class LegacyMediaRecords implements LegacyMediaMigration.Records {
    private final Connection sql;
    private final MongoDatabase mongo;
    private final Map<String, String> tables = new HashMap<>();
    LegacyMediaRecords(Connection sql, MongoDatabase mongo) throws Exception {
        this.sql = sql;this.mongo = mongo;
        for (String logical : List.of("PRODUCT", "product_reference_image", "ORGANIZATION", "COMPETITOR_PRODUCT")) {
            List<String> matches = new ArrayList<>();
            try (var rows = sql.getMetaData().getTables(sql.getCatalog(), null, "%", new String[]{"TABLE"})) {
                while (rows.next()) {
                    String actual = rows.getString("TABLE_NAME");
                    if (logical.equalsIgnoreCase(actual) && actual.matches("[A-Za-z0-9_]+")) matches.add(actual);
                }
            }
            if (matches.size() != 1) throw new IllegalStateException("Required table missing or ambiguous");
            tables.put(logical, "`" + matches.getFirst() + "`");
        }
        if (!mongo.listCollectionNames().into(new ArrayList<>()).contains("ANALYSIS_SESSION"))
            throw new IllegalStateException("Required Mongo collection missing");
    }
    private String table(String logical) { return tables.get(logical); }
    private boolean organizationExists(String org) throws Exception {
        try (var query = sql.prepareStatement("SELECT 1 FROM " + table("ORGANIZATION") + " WHERE BINARY OrgID = BINARY ?")) {
            query.setString(1, org);try (var rows = query.executeQuery()) { return rows.next(); }
        }
    }
    List<LegacyMediaMigration.Reference> inventory() throws Exception {
        List<LegacyMediaMigration.Reference> result = new ArrayList<>();
        try (var query = sql.createStatement();var rows = query.executeQuery("SELECT ProductID, OrgID, ReferenceImageUrl FROM " + table("PRODUCT"))) {
            while (rows.next()) {
                String org = rows.getString(2);
                result.add(new LegacyMediaMigration.Reference("PRODUCT", rows.getString(1), org, "products", rows.getString(3),
                        organizationExists(org) ? null : "Missing organization"));
            }
        }
        try (var query = sql.createStatement();var rows = query.executeQuery("SELECT r.ReferenceImageID, r.OrgID, r.ImageURL, p.OrgID FROM "
                + table("product_reference_image") + " r LEFT JOIN " + table("PRODUCT") + " p ON r.ProductID=p.ProductID")) {
            while (rows.next()) {
                String org = rows.getString(4);
                result.add(new LegacyMediaMigration.Reference("REFERENCE", rows.getString(1), org, "products", rows.getString(3),
                        org != null && org.equals(rows.getString(2)) && organizationExists(org) ? null : "Inconsistent reference ownership"));
            }
        }
        try (var query = sql.createStatement();var rows = query.executeQuery("SELECT CompetitorProductID, ReferenceImageURL FROM " + table("COMPETITOR_PRODUCT"))) {
            while (rows.next()) result.add(new LegacyMediaMigration.Reference("COMPETITOR", rows.getString(1), null, "products", rows.getString(2), "Global shared resource"));
        }
        for (Document session : mongo.getCollection("ANALYSIS_SESSION").find()) {
            Document context = session.get("Context", Document.class), media = session.get("MediaAsset", Document.class);
            if (media == null) continue;
            String org = context == null ? null : context.getString("OrgID");
            String problem = org != null && organizationExists(org) ? null : "Missing session organization";
            for (String field : List.of("OriginalImageUrl", "ResultImageUrl")) result.add(new LegacyMediaMigration.Reference(
                    field, session.get("_id"), org, "inspections", media.getString(field), problem));
        }
        return result;
    }
    public boolean replaceIfUnchanged(LegacyMediaMigration.Reference reference, String newUrl) throws Exception {
        if (!organizationExists(reference.organization())) return false;
        if (List.of("OriginalImageUrl", "ResultImageUrl").contains(reference.kind())) {
            return mongo.getCollection("ANALYSIS_SESSION").updateOne(and(eq("_id", reference.id()),
                    eq("Context.OrgID", reference.organization()), eq("MediaAsset." + reference.kind(), reference.url())),
                    set("MediaAsset." + reference.kind(), newUrl)).getModifiedCount() == 1;
        }
        String statement;
        if ("PRODUCT".equals(reference.kind())) statement = "UPDATE " + table("PRODUCT")
                + " SET ReferenceImageUrl=?, UpdatedAt=UpdatedAt WHERE ProductID=? AND BINARY OrgID=BINARY ? AND BINARY ReferenceImageUrl=BINARY ?";
        else if ("REFERENCE".equals(reference.kind())) statement = "UPDATE " + table("product_reference_image") + " r JOIN " + table("PRODUCT")
                + " p ON r.ProductID=p.ProductID SET r.ImageURL=?, r.UpdatedAt=r.UpdatedAt WHERE r.ReferenceImageID=?"
                + " AND BINARY r.OrgID=BINARY ? AND BINARY r.ImageURL=BINARY ? AND BINARY p.OrgID=BINARY r.OrgID";
        else return false;
        try (var query = sql.prepareStatement(statement)) {
            query.setString(1, newUrl);query.setString(2, (String) reference.id());
            query.setString(3, reference.organization());query.setString(4, reference.url());
            return query.executeUpdate() == 1;
        }
    }
}
