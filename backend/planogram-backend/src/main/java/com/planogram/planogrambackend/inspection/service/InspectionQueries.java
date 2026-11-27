package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryItemResponse;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryPageResponse;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@RequiredArgsConstructor
final class InspectionQueries {
    private final AnalysisSessionRepository sessionRepository;
    private final PlanogramRepository planogramRepository;
    private final StoreRepository storeRepository;
    private final StoreAccessService storeAccessService;
    private final InspectionAccess access;
    private static final Set<String> HISTORY_STATUSES = Set.of("PENDING", "PROCESSING", "COMPLETED", "FAILED");

    public InspectionHistoryPageResponse getHistory(
            int page,
            int size,
            String storeId,
            String planogramId,
            String status,
            Instant createdFrom,
            Instant createdTo) {
        access.requireInspectionReadRole();
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be non-negative and size must be between 1 and 100");
        }
        String normalizedStoreId = normalizeFilter(storeId);
        String normalizedPlanogramId = normalizeFilter(planogramId);
        String normalizedStatus = normalizeFilter(status);
        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase(java.util.Locale.ROOT);
            if (!HISTORY_STATUSES.contains(normalizedStatus)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported inspection status");
            }
        }
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "createdFrom must not be after createdTo");
        }

        String orgId = access.currentOrgId();
        List<String> accessibleStoreIds = storeAccessService.getAccessibleStoreIds();
        if (normalizedStoreId != null && !accessibleStoreIds.contains(normalizedStoreId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed");
        }
        var result = sessionRepository.findHistory(orgId, accessibleStoreIds, normalizedStoreId,
                normalizedPlanogramId, normalizedStatus, createdFrom, createdTo, page, size);
        List<InspectionHistoryItemResponse> content = result.getContent().stream()
                .map(this::toHistoryItem)
                .toList();
        return InspectionHistoryPageResponse.builder()
                .content(content)
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .first(result.isFirst())
                .last(result.isLast())
                .build();
    }

    public AnalysisSession getSessionById(String sessionId) {
        access.requireInspectionReadRole();
        String orgId = access.currentOrgId();
        AnalysisSession session = access.findSessionInCurrentOrganization(sessionId);
        var context = session.getContext();
        if (context == null || !orgId.equals(context.getOrgId())
                || context.getStoreId() == null || context.getStoreId().isBlank()
                || context.getPlanogramId() == null || context.getPlanogramId().isBlank()) {
            throw access.inspectionNotFound();
        }
        if (session.getInspectionSnapshot() != null) {
            access.validateSnapshotIdentity(session);
            var store = storeRepository.findByStoreIdAndOrgId(context.getStoreId(), orgId)
                    .orElseThrow(access::inspectionNotFound);
            storeAccessService.assertCanAccessStore(store);
        } else {
            // Historical sessions created before snapshot-v1 retain the previous
            // authorization path. Missing metadata is not fabricated.
            var planogram = planogramRepository.findByPlanogramIdAndStoreOrgId(context.getPlanogramId(), orgId)
                    .orElseThrow(access::inspectionNotFound);
            if (planogram.getStore() == null || !orgId.equals(planogram.getStore().getOrgId())
                    || !context.getStoreId().equals(planogram.getStoreId())
                    || !access.isActiveStoreInOrganization(context.getStoreId(), orgId)) {
                throw access.inspectionNotFound();
            }
            storeAccessService.assertCanAccessStore(planogram.getStore());
        }
        return session;
    }

    InspectionHistoryItemResponse toHistoryItem(AnalysisSession session) {
        var context = session.getContext();
        var snapshot = session.getInspectionSnapshot();
        var compliance = session.getComplianceResult();
        boolean hasBlockComparison = compliance != null && compliance.getModelVersion() != null
                && java.util.Set.of("block-compliance-v2", "planogram-compliance-v3", "planogram-audit-v4")
                        .contains(compliance.getModelVersion());
        boolean blockScoreAvailable = hasBlockComparison
                && !"UNAVAILABLE".equals(compliance.getBlockComplianceStatus())
                && compliance.getBlockComplianceScore() != null;
        return InspectionHistoryItemResponse.builder()
                .sessionId(session.getSessionId())
                .createdAt(session.getCreatedAt())
                .completedAt(session.getCompletedAt())
                .storeId(snapshot != null ? snapshot.getStoreId() : context == null ? null : context.getStoreId())
                .storeName(snapshot == null ? null : snapshot.getStoreName())
                .planogramId(snapshot != null ? snapshot.getPlanogramId() : context == null ? null : context.getPlanogramId())
                .planogramName(snapshot == null ? null : snapshot.getPlanogramName())
                .zoneCode(snapshot == null ? null : snapshot.getZoneCode())
                .zoneName(snapshot == null ? null : snapshot.getZoneName())
                .status(session.getStatus())
                .snapshotVersion(snapshot == null ? null : snapshot.getSnapshotVersion())
                .complianceModelVersion(compliance == null ? null : compliance.getModelVersion())
                .comparatorVersion(compliance == null ? null : compliance.getComparatorVersion())
                .blockComplianceScore(blockScoreAvailable ? compliance.getBlockComplianceScore() : null)
                .planogramComplianceScore(compliance != null
                        && ("planogram-compliance-v3".equals(compliance.getModelVersion()) || "planogram-audit-v4".equals(compliance.getModelVersion()))
                        && "AVAILABLE".equals(compliance.getPlanogramComplianceStatus())
                        ? compliance.getPlanogramComplianceScore() : null)
                .decision(compliance != null && "planogram-audit-v4".equals(compliance.getModelVersion()) ? compliance.getDecision() : null)
                .reviewRequired(compliance != null && "planogram-audit-v4".equals(compliance.getModelVersion()) ? compliance.getReviewRequired() : null)
                .quantityScore(compliance == null ? null : compliance.getQuantityScore())
                .failureReason("FAILED".equals(session.getStatus()) ? session.getFailureReason() : null)
                .build();
    }

    String normalizeFilter(String value) {
        if (value == null) return null;
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
