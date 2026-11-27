package com.planogram.planogrambackend.dashboard;

import com.planogram.planogrambackend.dashboard.repository.DashboardAggregationRepositoryImpl;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DashboardAggregationRepositoryTest {

    @Test
    void aggregationIsTenantScopedUsesCompleteFacingSemanticsAndProjectsLightRecentRows() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        Document result = new Document("summary", List.of(new Document("totalInspections", 5)
                .append("completedInspections", 2)
                .append("pendingInspections", 1)
                .append("processingInspections", 1)
                .append("failedInspections", 1)
                .append("averagePlanogramComplianceScore", 76.25)
                .append("eligiblePlanogramComplianceSessions", 2)))
                .append("daily", List.of(new Document("_id", "2026-10-10")
                        .append("inspectionCount", 5)
                        .append("averagePlanogramComplianceScore", 76.25)
                        .append("eligibleSessionCount", 2)))
                .append("recentInspections", List.of(new Document("sessionId", "session-a")
                        .append("createdAt", Date.from(Instant.parse("2026-10-10T10:00:00Z")))
                        .append("status", "COMPLETED")
                        .append("storeId", "store-a")
                        .append("storeName", "Frozen store")
                        .append("planogramComplianceScore", 76.25)))
                .append("recentStores", List.of(new Document("_id", "store-a")
                        .append("storeName", "Frozen store")
                        .append("lastInspectionAt", Date.from(Instant.parse("2026-10-10T10:00:00Z")))
                        .append("inspectionCount", 5)));
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("ANALYSIS_SESSION"), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(result), result));
        var repository = new DashboardAggregationRepositoryImpl(mongoTemplate);
        Instant from = Instant.parse("2026-10-01T00:00:00Z");
        Instant to = Instant.parse("2026-10-12T00:00:00Z");

        var response = repository.aggregate("org-a", List.of("store-a", "store-b"),
                from, to, "Asia/Bangkok");

        assertEquals(5, response.totalInspections());
        assertEquals(76.25, response.averagePlanogramComplianceScore());
        assertEquals("Frozen store", response.recentInspections().getFirst().storeName());

        ArgumentCaptor<Aggregation> captor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(captor.capture(), eq("ANALYSIS_SESSION"), eq(Document.class));
        String pipeline = captor.getValue().toString();
        assertTrue(pipeline.contains("Context.OrgID"));
        assertTrue(pipeline.contains("org-a"));
        assertTrue(pipeline.contains("planogram-audit-v4"));
        assertTrue(pipeline.contains("reviewRequiredAudits"));
        assertFalse(pipeline.contains("planogram-compliance-v3"));
        assertTrue(pipeline.contains("planogramComplianceStatus"));
        assertTrue(pipeline.contains("evaluationCoverage"));
        assertTrue(pipeline.contains("AVAILABLE"));
        assertFalse(pipeline.contains("block-compliance-v2"));
        assertTrue(pipeline.contains("$isNumber"));
        assertTrue(pipeline.contains("Asia/Bangkok"));
        assertTrue(pipeline.contains("CreatedAt"));
        assertTrue(pipeline.contains("InspectionSnapshot.storeName"));
        assertFalse(pipeline.contains("DetectedObject"));
        assertFalse(pipeline.contains("MediaAsset"));
        assertFalse(pipeline.contains("expectedBlocks"));
    }

    @Test
    void emptyFacetMapsCountsToZeroAndScoreToNull() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        Document result = new Document("summary", List.of())
                .append("daily", List.of())
                .append("recentInspections", List.of())
                .append("recentStores", List.of());
        when(mongoTemplate.aggregate(any(Aggregation.class), anyString(), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(result), result));

        var response = new DashboardAggregationRepositoryImpl(mongoTemplate).aggregate(
                "org-a", List.of(), Instant.parse("2026-10-01T00:00:00Z"),
                Instant.parse("2026-10-12T00:00:00Z"), "UTC");

        assertEquals(0, response.totalInspections());
        assertNull(response.averagePlanogramComplianceScore());
        assertTrue(response.recentInspections().isEmpty());
    }
}
