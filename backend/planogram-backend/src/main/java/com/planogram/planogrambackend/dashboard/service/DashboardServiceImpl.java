package com.planogram.planogrambackend.dashboard.service;

import com.planogram.planogrambackend.dashboard.dto.DashboardOverviewResponse;
import com.planogram.planogrambackend.dashboard.repository.DashboardAggregation;
import com.planogram.planogrambackend.dashboard.repository.DashboardAggregationRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final Duration DEFAULT_RANGE = Duration.ofDays(30);
    private static final Duration MAX_RANGE = Duration.ofDays(366);

    private final DashboardAggregationRepository dashboardAggregationRepository;
    private final StoreAccessService storeAccessService;

    @Override
    public DashboardOverviewResponse getOverview(Instant createdFrom, Instant createdTo,
                                                 String storeId, String timeZone) {
        Instant effectiveTo = createdTo == null ? Instant.now() : createdTo;
        Instant effectiveFrom = createdFrom == null ? effectiveTo.minus(DEFAULT_RANGE) : createdFrom;
        validateRange(effectiveFrom, effectiveTo);
        String effectiveTimeZone = validateTimeZone(timeZone);

        String organizationId = storeAccessService.currentOrganizationId();
        List<String> accessibleStoreIds = storeAccessService.getAccessibleStoreIds();
        String normalizedStoreId = normalize(storeId);
        List<String> selectedStoreIds = accessibleStoreIds;
        if (normalizedStoreId != null) {
            if (!accessibleStoreIds.contains(normalizedStoreId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Store access is not allowed");
            }
            selectedStoreIds = List.of(normalizedStoreId);
        }

        DashboardAggregation result = dashboardAggregationRepository.aggregate(
                organizationId, selectedStoreIds, effectiveFrom, effectiveTo, effectiveTimeZone);
        return mapResponse(result, effectiveFrom, effectiveTo, effectiveTimeZone, normalizedStoreId);
    }

    private void validateRange(Instant createdFrom, Instant createdTo) {
        if (createdFrom.isAfter(createdTo)) {
            throw new IllegalArgumentException("createdFrom must not be after createdTo");
        }
        if (Duration.between(createdFrom, createdTo).compareTo(MAX_RANGE) > 0) {
            throw new IllegalArgumentException("Dashboard date range cannot exceed 366 days");
        }
    }

    private String validateTimeZone(String timeZone) {
        String value = normalize(timeZone);
        if (value == null) return "UTC";
        try {
            return ZoneId.of(value).getId();
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("timeZone is invalid");
        }
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private DashboardOverviewResponse mapResponse(DashboardAggregation result,
                                                   Instant createdFrom,
                                                   Instant createdTo,
                                                   String timeZone,
                                                   String storeId) {
        return new DashboardOverviewResponse(
                createdFrom, createdTo, timeZone, storeId,
                result.totalInspections(), result.completedInspections(),
                result.pendingInspections(), result.processingInspections(),
                result.failedInspections(), result.averagePlanogramComplianceScore(),
                result.eligiblePlanogramComplianceSessions(),
                result.passedAudits(), result.nonCompliantAudits(), result.reviewRequiredAudits(), result.legacyCompletedSessions(),
                result.inspectionTrend().stream()
                        .map(row -> new DashboardOverviewResponse.InspectionTrendPoint(
                                row.date(), row.inspectionCount()))
                        .toList(),
                result.complianceTrend().stream()
                        .map(row -> new DashboardOverviewResponse.ComplianceTrendPoint(
                                row.date(), row.averagePlanogramComplianceScore(), row.eligibleSessionCount()))
                        .toList(),
                result.recentInspections().stream()
                        .map(row -> new DashboardOverviewResponse.RecentInspection(
                                row.sessionId(), row.createdAt(), row.completedAt(), row.status(),
                                row.storeId(), row.storeName(), row.planogramId(), row.planogramName(),
                                row.comparatorVersion(), row.planogramComplianceScore(), row.decision(), row.reviewRequired()))
                        .toList(),
                result.recentStores().stream()
                        .map(row -> new DashboardOverviewResponse.RecentStore(
                                row.storeId(), row.storeName(), row.lastInspectionAt(), row.inspectionCount()))
                        .toList());
    }
}
