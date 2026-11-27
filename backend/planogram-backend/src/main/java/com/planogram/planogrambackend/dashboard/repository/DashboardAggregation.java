package com.planogram.planogrambackend.dashboard.repository;

import java.time.Instant;
import java.util.List;

public record DashboardAggregation(
        long totalInspections,
        long completedInspections,
        long pendingInspections,
        long processingInspections,
        long failedInspections,
        Double averagePlanogramComplianceScore,
        long eligiblePlanogramComplianceSessions,
        long passedAudits,
        long nonCompliantAudits,
        long reviewRequiredAudits,
        long legacyCompletedSessions,
        List<InspectionTrendRow> inspectionTrend,
        List<ComplianceTrendRow> complianceTrend,
        List<RecentInspectionRow> recentInspections,
        List<RecentStoreRow> recentStores
) {
    public record InspectionTrendRow(String date, long inspectionCount) {
    }

    public record ComplianceTrendRow(String date, Double averagePlanogramComplianceScore,
                                     long eligibleSessionCount) {
    }

    public record RecentInspectionRow(
            String sessionId,
            Instant createdAt,
            Instant completedAt,
            String status,
            String storeId,
            String storeName,
            String planogramId,
            String planogramName,
            String comparatorVersion,
            Double planogramComplianceScore,
            String decision,
            Boolean reviewRequired
    ) {
    }

    public record RecentStoreRow(String storeId, String storeName, Instant lastInspectionAt,
                                 long inspectionCount) {
    }
}
