package com.planogram.planogrambackend.media.migration;

import com.mongodb.MongoClientSettings;
import com.mongodb.client.*;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real inventory/update adapter with mock JDBC/Mongo boundaries only. */
class LegacyMediaRecordsTest {
    private Connection sql;
    private MongoDatabase mongo;
    private MongoCollection<Document> sessions;
    private LegacyMediaRecords records;
    private Statement query;
    static ResultSet rows(String[]... data) throws Exception {
        var rows = mock(ResultSet.class);int[] index = {-1};
        when(rows.next()).thenAnswer(call -> ++index[0] < data.length);
        when(rows.getString(anyInt())).thenAnswer(call -> data[index[0]][(int) call.getArgument(0) - 1]);
        return rows;
    }
    @SuppressWarnings("unchecked")
    @BeforeEach void setup() throws Exception {
        sql = mock(Connection.class);mongo = mock(MongoDatabase.class);sessions = mock(MongoCollection.class);
        var metadata = mock(DatabaseMetaData.class);when(sql.getMetaData()).thenReturn(metadata);
        when(metadata.getTables(any(), any(), any(), any())).thenAnswer(call -> {
            var tableRows = mock(ResultSet.class);var names = List.of("product", "product_reference_image", "ORGANIZATION", "COMPETITOR_PRODUCT").iterator();
            when(tableRows.next()).thenAnswer(ignored -> names.hasNext());when(tableRows.getString("TABLE_NAME")).thenAnswer(ignored -> names.next());return tableRows;
        });
        var collections = mock(ListCollectionNamesIterable.class);when(mongo.listCollectionNames()).thenReturn(collections);
        when(collections.into(any())).thenAnswer(call -> { ((List<String>)call.getArgument(0)).add("ANALYSIS_SESSION");return call.getArgument(0); });
        when(mongo.getCollection("ANALYSIS_SESSION")).thenReturn(sessions);
        when(sql.prepareStatement(startsWith("SELECT 1"))).thenAnswer(call -> {
            var statement = mock(PreparedStatement.class);String[] org = {null};
            doAnswer(binding -> { org[0] = binding.getArgument(1);return null; }).when(statement).setString(eq(1), any());
            when(statement.executeQuery()).thenAnswer(ignored -> "org-a".equals(org[0]) ? rows(new String[]{"1"}) : rows());return statement;
        });
        query = mock(Statement.class);when(sql.createStatement()).thenReturn(query);
        when(query.executeQuery("SELECT ProductID, OrgID, ReferenceImageUrl FROM `product`"))
                .thenAnswer(call -> rows(new String[]{"p", "org-a", "http://localhost:9000/legacy/product.png"}));
        when(query.executeQuery(startsWith("SELECT r.ReferenceImageID")))
                .thenAnswer(call -> rows(new String[]{"r", "org-a", "http://localhost:9000/legacy/reference.png", "org-a"}));
        when(query.executeQuery(startsWith("SELECT CompetitorProductID")))
                .thenAnswer(call -> rows(new String[]{"c", "http://localhost:9000/legacy/shared.png"}));
        var documents = List.of(new Document("_id", "mongo-id").append("Context", new Document("OrgID", "org-a"))
                .append("MediaAsset", new Document("OriginalImageUrl", "http://localhost:9000/legacy/original.png")
                        .append("ResultImageUrl", "http://localhost:9000/legacy/result.png"))).iterator();
        var found = mock(FindIterable.class);var cursor = mock(MongoCursor.class);
        when(sessions.find()).thenReturn(found);when(found.iterator()).thenReturn(cursor);
        when(cursor.hasNext()).thenAnswer(call -> documents.hasNext());when(cursor.next()).thenAnswer(call -> documents.next());
        records = new LegacyMediaRecords(sql, mongo);
    }
    @Test void inventoryUsesProductParentAndStoredSessionOrganization() throws Exception {
        var found = records.inventory();assertEquals(5, found.size());
        for (var reference : found) {
            if (reference.kind().equals("COMPETITOR")) { assertNull(reference.organization());assertNotNull(reference.ownershipProblem()); }
            else { assertEquals("org-a", reference.organization());assertNull(reference.ownershipProblem()); }
        }
        verify(sql, never()).prepareStatement(startsWith("UPDATE"));verify(sessions, never()).updateOne(any(), any(Bson.class));
    }
    @Test void inconsistentReferenceOrMissingProductOrganizationIsAmbiguous() throws Exception {
        when(query.executeQuery(startsWith("SELECT r.ReferenceImageID")))
                .thenAnswer(call -> rows(new String[]{"r", "org-b", "http://localhost:9000/legacy/reference.png", "org-a"}));
        when(query.executeQuery("SELECT ProductID, OrgID, ReferenceImageUrl FROM `product`"))
                .thenAnswer(call -> rows(new String[]{"p", "missing-org", "http://localhost:9000/legacy/product.png"}));
        var found = records.inventory();
        assertNotNull(found.stream().filter(r -> r.kind().equals("REFERENCE")).findFirst().orElseThrow().ownershipProblem());
        assertNotNull(found.stream().filter(r -> r.kind().equals("PRODUCT")).findFirst().orElseThrow().ownershipProblem());
    }
    @Test void sqlUpdateUsesOldUrlAndOrganizationAndPreservesTimestamps() throws Exception {
        var update = mock(PreparedStatement.class);when(sql.prepareStatement(startsWith("UPDATE"))).thenReturn(update);when(update.executeUpdate()).thenReturn(1);
        String old = "http://localhost:9000/legacy/product.png", target = "/api/media/files/org-a/products/id.png";
        for (String kind : List.of("PRODUCT", "REFERENCE")) assertTrue(records.replaceIfUnchanged(
                new LegacyMediaMigration.Reference(kind, "id", "org-a", "products", old, null), target));
        var queries = ArgumentCaptor.forClass(String.class);verify(sql, times(4)).prepareStatement(queries.capture());
        var updates = queries.getAllValues().stream().filter(q -> q.startsWith("UPDATE")).toList();
        assertEquals(2, updates.size());
        assertTrue(updates.getFirst().contains("SET ReferenceImageUrl=?, UpdatedAt=UpdatedAt"));
        assertTrue(updates.getFirst().contains("BINARY OrgID=BINARY ? AND BINARY ReferenceImageUrl=BINARY ?"));
        assertTrue(updates.getLast().contains("JOIN `product` p"));
        assertTrue(updates.getLast().contains("BINARY p.OrgID=BINARY r.OrgID"));
        verify(update, times(2)).setString(1, target);verify(update, times(2)).setString(2, "id");
        verify(update, times(2)).setString(3, "org-a");verify(update, times(2)).setString(4, old);
    }
    @Test void mongoUpdateIsUrlOnlyAndConditionedOnIdOrgAndOldUrl() throws Exception {
        when(sessions.updateOne(any(Bson.class), any(Bson.class))).thenReturn(UpdateResult.acknowledged(1, 1L, null));
        var reference = new LegacyMediaMigration.Reference("ResultImageUrl", "mongo-id", "org-a", "inspections", "old-url", null);
        assertTrue(records.replaceIfUnchanged(reference, "new-url"));
        var filter = ArgumentCaptor.forClass(Bson.class);var update = ArgumentCaptor.forClass(Bson.class);
        verify(sessions).updateOne(filter.capture(), update.capture());
        var registry = MongoClientSettings.getDefaultCodecRegistry();
        var queryDocument = filter.getValue().toBsonDocument(Document.class, registry);
        var conditions = new org.bson.BsonDocument();
        if (queryDocument.containsKey("$and")) queryDocument.getArray("$and").forEach(clause -> conditions.putAll(clause.asDocument()));
        else conditions.putAll(queryDocument);
        assertEquals(3, conditions.size());
        assertEquals("mongo-id", conditions.getString("_id").getValue());assertEquals("org-a", conditions.getString("Context.OrgID").getValue());
        assertEquals("old-url", conditions.getString("MediaAsset.ResultImageUrl").getValue());
        assertEquals(1, update.getValue().toBsonDocument(Document.class, registry).getDocument("$set").size());
        assertEquals("new-url", update.getValue().toBsonDocument(Document.class, registry).getDocument("$set").getString("MediaAsset.ResultImageUrl").getValue());
    }
    @Test void missingOrganizationPreventsDatabaseUpdate() throws Exception {
        assertFalse(records.replaceIfUnchanged(new LegacyMediaMigration.Reference("PRODUCT", "id", "missing", "products", "old", null), "new"));
        verify(sql, never()).prepareStatement(startsWith("UPDATE"));verifyNoInteractions(sessions);
    }
}
