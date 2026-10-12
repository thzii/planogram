package com.planogram.planogrambackend.inspection.repository;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnalysisSessionHistoryRepositoryTest {

    @Test
    void queryScopesCountAndDataAndUsesStableSortAndLightProjection() {
        MongoTemplate mongo = mock(MongoTemplate.class);
        when(mongo.count(any(Query.class), eq(AnalysisSession.class))).thenReturn(21L);
        when(mongo.find(any(Query.class), eq(AnalysisSession.class))).thenReturn(List.of(new AnalysisSession()));
        var repository = new AnalysisSessionHistoryRepositoryImpl(mongo);
        Instant from = Instant.parse("2026-10-01T00:00:00Z");
        Instant to = Instant.parse("2026-10-11T23:59:59Z");

        var result = repository.findHistory("org-a", List.of("store-a", "store-b"), null,
                "planogram-a", "COMPLETED", from, to, 1, 10);

        assertEquals(21, result.getTotalElements());
        ArgumentCaptor<Query> count = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Query> data = ArgumentCaptor.forClass(Query.class);
        verify(mongo).count(count.capture(), eq(AnalysisSession.class));
        verify(mongo).find(data.capture(), eq(AnalysisSession.class));
        Document filter = data.getValue().getQueryObject();
        assertEquals("org-a", filter.get("Context.OrgID"));
        assertEquals(List.of("store-a", "store-b"), ((Document) filter.get("Context.StoreID")).get("$in"));
        assertEquals("planogram-a", filter.get("Context.PlanogramID"));
        assertEquals("COMPLETED", filter.get("Status"));
        assertEquals(from, ((Document) filter.get("CreatedAt")).get("$gte"));
        assertEquals(to, ((Document) filter.get("CreatedAt")).get("$lte"));
        assertEquals(new Document("CreatedAt", -1).append("SessionID", -1), data.getValue().getSortObject());
        assertEquals(10, data.getValue().getSkip());
        assertEquals(10, data.getValue().getLimit());
        Document fields = data.getValue().getFieldsObject();
        assertEquals(1, fields.get("InspectionSnapshot.storeName"));
        assertEquals(1, fields.get("complianceResult.blockComplianceScore"));
        assertFalse(fields.containsKey("DetectedObject"));
        assertFalse(fields.containsKey("MediaAsset"));
        assertFalse(fields.containsKey("complianceResult.expectedBlocks"));
        assertEquals(filter, count.getValue().getQueryObject());
    }

    @Test
    void explicitStoreFilterRemainsTenantScopedWithoutDuplicateCriteria() {
        Query query = AnalysisSessionHistoryRepositoryImpl.buildQuery("org-a", List.of("store-a"), "store-a",
                null, null, null, null);
        assertEquals("org-a", query.getQueryObject().get("Context.OrgID"));
        assertEquals("store-a", query.getQueryObject().get("Context.StoreID"));
    }
}
