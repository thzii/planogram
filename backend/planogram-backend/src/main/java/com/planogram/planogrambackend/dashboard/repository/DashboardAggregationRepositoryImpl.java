package com.planogram.planogrambackend.dashboard.repository;

import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class DashboardAggregationRepositoryImpl implements DashboardAggregationRepository {

    private static final String COLLECTION = "ANALYSIS_SESSION";
    private static final int RECENT_INSPECTION_LIMIT = 8;
    private static final int RECENT_STORE_LIMIT = 5;

    private final MongoTemplate mongoTemplate;

    @Override
    public DashboardAggregation aggregate(String organizationId, List<String> storeIds,
                                          Instant createdFrom, Instant createdTo, String timeZone) {
        Document match = new Document("Context.OrgID", organizationId)
                .append("Context.StoreID", new Document("$in", storeIds))
                .append("CreatedAt", new Document("$gte", Date.from(createdFrom))
                        .append("$lte", Date.from(createdTo)));

        Document eligibleScore = eligiblePlanogramScoreExpression();
        Document summaryGroup = new Document("_id", null)
                .append("totalInspections", new Document("$sum", 1))
                .append("completedInspections", statusCount("COMPLETED"))
                .append("pendingInspections", statusCount("PENDING"))
                .append("processingInspections", statusCount("PROCESSING"))
                .append("failedInspections", statusCount("FAILED"))
                .append("passedAudits", auditCount("PASS"))
                .append("nonCompliantAudits", auditCount("FAIL"))
                .append("reviewRequiredAudits", auditCount("REVIEW_REQUIRED"))
                .append("legacyCompletedSessions", new Document("$sum", new Document("$cond", List.of(
                        new Document("$and", List.of(new Document("$eq", List.of("$Status", "COMPLETED")),
                                new Document("$ne", List.of("$complianceResult.modelVersion", "planogram-audit-v4")))), 1, 0))))
                .append("averagePlanogramComplianceScore", new Document("$avg",
                        new Document("$cond", nullableScoreCondition(eligibleScore))))
                .append("eligiblePlanogramComplianceSessions", new Document("$sum",
                        new Document("$cond", List.of(eligibleScore, 1, 0))));

        Document dailyGroup = new Document("_id", new Document("$dateToString",
                new Document("format", "%Y-%m-%d")
                        .append("date", "$CreatedAt")
                        .append("timezone", timeZone)))
                .append("inspectionCount", new Document("$sum", 1))
                .append("averagePlanogramComplianceScore", new Document("$avg",
                        new Document("$cond", nullableScoreCondition(eligibleScore))))
                .append("eligibleSessionCount", new Document("$sum",
                        new Document("$cond", List.of(eligibleScore, 1, 0))));

        Document recentProjection = new Document("_id", 0)
                .append("sessionId", "$SessionID")
                .append("createdAt", "$CreatedAt")
                .append("completedAt", "$CompletedAt")
                .append("status", "$Status")
                .append("storeId", "$Context.StoreID")
                .append("storeName", "$InspectionSnapshot.storeName")
                .append("planogramId", "$Context.PlanogramID")
                .append("planogramName", "$InspectionSnapshot.planogramName")
                .append("comparatorVersion", "$complianceResult.comparatorVersion")
                .append("decision", "$complianceResult.decision")
                .append("reviewRequired", "$complianceResult.reviewRequired")
                .append("planogramComplianceScore", new Document("$cond",
                        nullableScoreCondition(eligibleScore)));

        Document recentStoreGroup = new Document("_id", "$Context.StoreID")
                .append("storeName", new Document("$first", "$InspectionSnapshot.storeName"))
                .append("lastInspectionAt", new Document("$first", "$CreatedAt"))
                .append("inspectionCount", new Document("$sum", 1));

        Document facet = new Document()
                .append("summary", List.of(new Document("$group", summaryGroup)))
                .append("daily", List.of(
                        new Document("$group", dailyGroup),
                        new Document("$sort", new Document("_id", 1))))
                .append("recentInspections", List.of(
                        new Document("$sort", new Document("CreatedAt", -1).append("SessionID", -1)),
                        new Document("$limit", RECENT_INSPECTION_LIMIT),
                        new Document("$project", recentProjection)))
                .append("recentStores", List.of(
                        new Document("$sort", new Document("CreatedAt", -1).append("SessionID", -1)),
                        new Document("$group", recentStoreGroup),
                        new Document("$sort", new Document("lastInspectionAt", -1).append("_id", 1)),
                        new Document("$limit", RECENT_STORE_LIMIT)));

        List<AggregationOperation> operations = List.of(
                context -> new Document("$match", match),
                context -> new Document("$facet", facet)
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(operations), COLLECTION, Document.class);
        Document root = results.getUniqueMappedResult();
        return mapResult(root == null ? new Document() : root);
    }

    private Document auditCount(String decision) {
        return new Document("$sum", new Document("$cond", List.of(new Document("$and", List.of(
                new Document("$eq", List.of("$Status", "COMPLETED")),
                new Document("$eq", List.of("$complianceResult.modelVersion", "planogram-audit-v4")),
                new Document("$eq", List.of("$complianceResult.decision", decision)))), 1, 0)));
    }

    private Document statusCount(String status) {
        return new Document("$sum", new Document("$cond", List.of(
                new Document("$eq", List.of("$Status", status)), 1, 0)));
    }

    private Document eligiblePlanogramScoreExpression() {
        return new Document("$and", List.of(
                new Document("$eq", List.of("$Status", "COMPLETED")),
                new Document("$eq", List.of("$complianceResult.modelVersion", "planogram-audit-v4")),
                new Document("$eq", List.of("$complianceResult.planogramComplianceStatus", "AVAILABLE")),
                new Document("$eq", List.of("$complianceResult.blockComplianceStatus", "AVAILABLE")),
                new Document("$eq", List.of("$complianceResult.evaluationCoverage", 100)),
                new Document("$isNumber", "$complianceResult.planogramComplianceScore"),
                new Document("$gte", List.of("$complianceResult.planogramComplianceScore", 0)),
                new Document("$lte", List.of("$complianceResult.planogramComplianceScore", 100))
        ));
    }

    private List<Object> nullableScoreCondition(Document eligibleScore) {
        List<Object> values = new ArrayList<>();
        values.add(eligibleScore);
        values.add("$complianceResult.planogramComplianceScore");
        values.add(null);
        return values;
    }

    private DashboardAggregation mapResult(Document root) {
        Document summary = documents(root, "summary").stream().findFirst().orElse(new Document());
        List<DashboardAggregation.InspectionTrendRow> inspectionTrend = new ArrayList<>();
        List<DashboardAggregation.ComplianceTrendRow> complianceTrend = new ArrayList<>();
        for (Document row : documents(root, "daily")) {
            String date = row.getString("_id");
            inspectionTrend.add(new DashboardAggregation.InspectionTrendRow(
                    date, longValue(row.get("inspectionCount"))));
            complianceTrend.add(new DashboardAggregation.ComplianceTrendRow(
                    date, doubleValue(row.get("averagePlanogramComplianceScore")),
                    longValue(row.get("eligibleSessionCount"))));
        }

        List<DashboardAggregation.RecentInspectionRow> recentInspections = documents(root, "recentInspections")
                .stream()
                .map(row -> new DashboardAggregation.RecentInspectionRow(
                        row.getString("sessionId"), instantValue(row.get("createdAt")),
                        instantValue(row.get("completedAt")), row.getString("status"),
                        row.getString("storeId"), row.getString("storeName"),
                        row.getString("planogramId"), row.getString("planogramName"),
                        row.getString("comparatorVersion"), doubleValue(row.get("planogramComplianceScore")),
                        row.getString("decision"), row.getBoolean("reviewRequired")))
                .toList();

        List<DashboardAggregation.RecentStoreRow> recentStores = documents(root, "recentStores")
                .stream()
                .map(row -> new DashboardAggregation.RecentStoreRow(
                        row.getString("_id"), row.getString("storeName"),
                        instantValue(row.get("lastInspectionAt")), longValue(row.get("inspectionCount"))))
                .toList();

        return new DashboardAggregation(
                longValue(summary.get("totalInspections")),
                longValue(summary.get("completedInspections")),
                longValue(summary.get("pendingInspections")),
                longValue(summary.get("processingInspections")),
                longValue(summary.get("failedInspections")),
                doubleValue(summary.get("averagePlanogramComplianceScore")),
                longValue(summary.get("eligiblePlanogramComplianceSessions")),
                longValue(summary.get("passedAudits")), longValue(summary.get("nonCompliantAudits")),
                longValue(summary.get("reviewRequiredAudits")), longValue(summary.get("legacyCompletedSessions")),
                inspectionTrend, complianceTrend, recentInspections, recentStores);
    }

    private List<Document> documents(Document document, String key) {
        Object value = document.get(key);
        if (!(value instanceof List<?> values)) return List.of();
        return values.stream().filter(Document.class::isInstance).map(Document.class::cast).toList();
    }

    private long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private Double doubleValue(Object value) {
        return value instanceof Number number ? number.doubleValue() : null;
    }

    private Instant instantValue(Object value) {
        if (value instanceof Instant instant) return instant;
        if (value instanceof Date date) return date.toInstant();
        return null;
    }
}
