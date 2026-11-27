package com.planogram.planogrambackend.dashboard.dto;

import java.time.Instant;
import java.util.List;

public record DashboardOverviewResponse(
        Instant createdFrom,
        Instant createdTo,
        String timeZone,
        String storeId,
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
        List<InspectionTrendPoint> inspectionTrend,
        List<ComplianceTrendPoint> complianceTrend,
        List<RecentInspection> recentInspections,
        List<RecentStore> recentStores
) {
    public record InspectionTrendPoint(String date, long inspectionCount) {
    }

    public record ComplianceTrendPoint(
            String date,
            Double averagePlanogramComplianceScore,
            long eligibleSessionCount
    ) {
    }

    public record RecentInspection(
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

    public record RecentStore(
            String storeId,
            String storeName,
            Instant lastInspectionAt,
            long inspectionCount
    ) {
    }
}
