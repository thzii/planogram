package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import com.planogram.planogrambackend.inspection.dto.event.InspectionRequestEvent;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryItemResponse;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryPageResponse;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class InspectionServiceImpl implements InspectionService {

    private static final Set<String> HISTORY_STATUSES = Set.of("PENDING", "PROCESSING", "COMPLETED", "FAILED");

    private final AnalysisSessionRepository sessionRepository;
    private final InspectionProducer inspectionProducer;
    private final PlanogramService planogramService;
    private final PlanogramRepository planogramRepository;
    private final StoreRepository storeRepository;
    private final StoreAccessService storeAccessService;

    @Override
    @Transactional(readOnly = true)
    public InspectionHistoryPageResponse getHistory(
            int page,
            int size,
            String storeId,
            String planogramId,
            String status,
            Instant createdFrom,
            Instant createdTo) {
        requireInspectionReadRole();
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

        String orgId = currentOrgId();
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

    @Override
    @Transactional
    public AnalysisSession createAnalysisSession(AnalyzeRequest request) {

        String currentOrgId = storeAccessService.currentOrganizationId();
        String currentUserId = storeAccessService.currentUserId();
        if (request == null || request.getPlanogramId() == null || request.getPlanogramId().isBlank()
                || request.getOriginalImageUrl() == null || request.getOriginalImageUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Planogram and image are required");
        }
        var planogram = planogramService.getPlanogramById(request.getPlanogramId());
        java.time.LocalDate today = java.time.LocalDate.now();
        if (!"ACTIVE".equals(planogram.getStatus())
                || planogram.getValidFrom() == null || planogram.getValidFrom().isAfter(today)
                || (planogram.getValidTo() != null && planogram.getValidTo().isBefore(today))) {
            throw new ApiException(HttpStatus.CONFLICT, "PLANOGRAM_NOT_ACTIVE",
                    "Only an active Planogram within its validity period can be inspected");
        }
        var store = storeAccessService.requireAccessibleStore(request.getStoreId(), true);
        com.planogram.planogrambackend.media.service.MediaAccess.requireOwnedUrl(request.getOriginalImageUrl());
        if (!java.util.Objects.equals(planogram.getStoreId(), request.getStoreId())
                || !isActiveStoreInOrganization(request.getStoreId(), currentOrgId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store must match the organization's planogram");
        }
        SessionContext context = new SessionContext(currentOrgId, currentUserId, request.getStoreId(), request.getPlanogramId());
        Instant capturedAt = Instant.now();
        InspectionSnapshot inspectionSnapshot = captureSnapshot(planogram, store, capturedAt);

        MediaAsset media = new MediaAsset();
        media.setOriginalImageUrl(request.getOriginalImageUrl());

        AnalysisSession session = new AnalysisSession();
        session.setSessionId(UUID.randomUUID().toString());
        session.setContext(context);
        session.setMediaAsset(media);
        session.setInspectionSnapshot(inspectionSnapshot);
        session.setZoneX1(request.getZoneX1());
        session.setZoneY1(request.getZoneY1());
        session.setZoneX2(request.getZoneX2());
        session.setZoneY2(request.getZoneY2());
        session.setStatus("PENDING");
        session.setCreatedAt(capturedAt);

        session = sessionRepository.save(session);
        InspectionRequestEvent event = InspectionRequestEvent.builder()
                .sessionId(session.getSessionId())
                .orgId(currentOrgId)
                .planogramId(request.getPlanogramId())
                .storeId(request.getStoreId())
                .originalImageUrl(request.getOriginalImageUrl())
                .inspectionSnapshot(inspectionSnapshot)
                .zoneX1(request.getZoneX1())
                .zoneY1(request.getZoneY1())
                .zoneX2(request.getZoneX2())
                .zoneY2(request.getZoneY2())
                .timestamp(System.currentTimeMillis())
                .build();

        inspectionProducer.sendAnalysisRequest(event);

        return session;
    }
    @Override
    @Transactional
    public void updateSessionWithAiResult(AiResultRequest request) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Worker authentication is required");
        }
        if (!(authentication instanceof AiWorkerAuthenticationToken)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Worker authentication is required");
        }
        if (request == null || request.getSessionId() == null || request.getSessionId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Session is required");
        }
        // Worker trust is enforced above; browser READ policy must not govern callbacks.
        AnalysisSession session = findSessionInCurrentOrganization(request.getSessionId());
        var context = session.getContext();
        if (context == null || !currentOrgId().equals(context.getOrgId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inspection session not found");
        }
        if (!"COMPLETED".equals(request.getStatus()) && !"FAILED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Callback status must be COMPLETED or FAILED");
        }
        // A repeated callback after a lost HTTP acknowledgement must not overwrite a result.
        if ("COMPLETED".equals(session.getStatus()) || "FAILED".equals(session.getStatus())) return;
        if (!"PENDING".equals(session.getStatus()) && !"PROCESSING".equals(session.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Inspection session cannot accept a result");
        }
        if (context.getPlanogramId() == null || context.getPlanogramId().isBlank()
                || context.getStoreId() == null || context.getStoreId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inspection resource is invalid");
        }
        validateFrozenInputOrLegacyResources(session);
        if ("COMPLETED".equals(request.getStatus()) && (request.getComplianceResult() == null
                || !java.util.Set.of("quantity-presence-v1", "block-compliance-v2")
                        .contains(request.getComplianceResult().getModelVersion()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An authoritative compliance snapshot is required");
        }
        if ("COMPLETED".equals(request.getStatus())
                && "block-compliance-v2".equals(request.getComplianceResult().getModelVersion())
                && (request.getComplianceResult().getComparatorVersion() == null
                    || request.getComplianceResult().getBlockComplianceStatus() == null
                    || request.getComplianceResult().getExpectedBlocks() == null
                    || request.getComplianceResult().getObservedBlocks() == null
                    || request.getComplianceResult().getMatchedBlocks() == null
                    || request.getComplianceResult().getEvaluationLimitations() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A complete block compliance snapshot is required");
        }
        if (request.getMediaAsset() != null) {
            com.planogram.planogrambackend.media.service.MediaAccess.requireOwnedUrl(request.getMediaAsset().getResultImageUrl());
        }
        session.setStatus(request.getStatus() != null ? request.getStatus() : "COMPLETED");
        session.setAiModelVersion(request.getAiModelVersion());
        session.setProcessingTimeMs(request.getProcessingTimeMs());
        session.setTotalComplianceScore(request.getTotalComplianceScore());
        session.setRecognitionScore(request.getRecognitionScore());
        session.setComplianceResult(request.getComplianceResult());
        session.setFailureReason(request.getFailureReason());
        session.setComplianceGrade(request.getComplianceGrade());
        session.setCompletedAt(Instant.now());

        if (session.getMediaAsset() != null && request.getMediaAsset() != null) {
            session.getMediaAsset().setResultImageUrl(request.getMediaAsset().getResultImageUrl());
            session.getMediaAsset().setFileSize(request.getMediaAsset().getFileSize());
            session.getMediaAsset().setImageWidth(request.getMediaAsset().getImageWidth());
            session.getMediaAsset().setImageHeight(request.getMediaAsset().getImageHeight());
            session.getMediaAsset().setQualityWarnings(request.getMediaAsset().getQualityWarnings());
        }

        session.setDetectedObjects(request.getDetectedObjects());
        session.setSessionKpiResults(request.getSessionKpiResults());
        session.setMetricLogs(request.getMetricLogs());
        session.setBrandSummaryReports(request.getBrandSummaryReports());
        sessionRepository.save(session);
    }
    @Override
    @Transactional(readOnly = true)
    public AnalysisSession getSessionById(String sessionId) {
        requireInspectionReadRole();
        String orgId = currentOrgId();
        AnalysisSession session = findSessionInCurrentOrganization(sessionId);
        var context = session.getContext();
        if (context == null || !orgId.equals(context.getOrgId())
                || context.getStoreId() == null || context.getStoreId().isBlank()
                || context.getPlanogramId() == null || context.getPlanogramId().isBlank()) {
            throw inspectionNotFound();
        }
        if (session.getInspectionSnapshot() != null) {
            validateSnapshotIdentity(session);
            var store = storeRepository.findByStoreIdAndOrgId(context.getStoreId(), orgId)
                    .orElseThrow(this::inspectionNotFound);
            storeAccessService.assertCanAccessStore(store);
        } else {
            // Historical sessions created before snapshot-v1 retain the previous
            // authorization path. Missing metadata is not fabricated.
            var planogram = planogramRepository.findByPlanogramIdAndStoreOrgId(context.getPlanogramId(), orgId)
                    .orElseThrow(this::inspectionNotFound);
            if (planogram.getStore() == null || !orgId.equals(planogram.getStore().getOrgId())
                    || !context.getStoreId().equals(planogram.getStoreId())
                    || !isActiveStoreInOrganization(context.getStoreId(), orgId)) {
                throw inspectionNotFound();
            }
            storeAccessService.assertCanAccessStore(planogram.getStore());
        }
        return session;
    }

    private InspectionHistoryItemResponse toHistoryItem(AnalysisSession session) {
        var context = session.getContext();
        var snapshot = session.getInspectionSnapshot();
        var compliance = session.getComplianceResult();
        boolean isBlockV2 = compliance != null && "block-compliance-v2".equals(compliance.getModelVersion());
        boolean blockScoreAvailable = isBlockV2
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
                .quantityScore(compliance == null ? null : compliance.getQuantityScore())
                .failureReason("FAILED".equals(session.getStatus()) ? session.getFailureReason() : null)
                .build();
    }

    private void requireInspectionReadRole() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        boolean allowedRole = authentication.getAuthorities().stream().anyMatch(authority ->
                "ROLE_ADMIN".equals(authority.getAuthority())
                        || "ROLE_FIELD_AGENT".equals(authority.getAuthority())
                        || "ROLE_SALES_MANAGER".equals(authority.getAuthority()));
        if (!allowedRole) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Inspection read is not authorized");
        }
    }

    private String normalizeFilter(String value) {
        if (value == null) return null;
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private InspectionSnapshot captureSnapshot(
            com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse planogram,
            com.planogram.planogrambackend.store.entity.Store store,
            Instant capturedAt) {
        InspectionSnapshot snapshot = new InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");
        snapshot.setCapturedAt(capturedAt);
        snapshot.setStoreId(store.getStoreId());
        snapshot.setStoreCode(store.getStoreCode());
        snapshot.setStoreName(store.getStoreName());
        snapshot.setPlanogramId(planogram.getPlanogramId());
        snapshot.setPlanogramCode(planogram.getCode());
        snapshot.setPlanogramName(planogram.getName());
        snapshot.setPlanogramDescription(planogram.getDescription());
        snapshot.setZoneCode(planogram.getZoneCode());
        snapshot.setZoneName(planogram.getZoneName());
        snapshot.setValidFrom(planogram.getValidFrom());
        snapshot.setValidTo(planogram.getValidTo());
        snapshot.setPlanogramStatus(planogram.getStatus());
        if (planogram.getLayout() != null) {
            snapshot.setLayout(new InspectionSnapshot.LayoutSnapshot(
                    planogram.getLayout().getRows(), planogram.getLayout().getColumns()));
        }
        List<InspectionSnapshot.ProductBlockSnapshot> blocks = new ArrayList<>();
        if (planogram.getProducts() != null) {
            for (var product : planogram.getProducts()) {
                blocks.add(new InspectionSnapshot.ProductBlockSnapshot(
                        product.getPlanogramProductId(), product.getProductId(), product.getSkuCode(),
                        product.getProductName(), product.getExpectedQuantity(), product.getExpectedRow(),
                        product.getExpectedOrder(), product.getExpectedPosition()));
            }
        }
        snapshot.setProducts(List.copyOf(blocks));
        snapshot.setCompetitorProductIds(planogram.getCompetitorProducts() == null ? List.of()
                : planogram.getCompetitorProducts().stream()
                        .map(product -> product.getCompetitorProductId()).filter(java.util.Objects::nonNull).toList());
        snapshot.setKpiRules(copyMap(planogram.getKpiRules()));
        snapshot.setTargetMetrics(copyMap(planogram.getTargetMetrics()));
        return snapshot;
    }

    private Map<String, Object> copyMap(Map<String, Object> source) {
        return source == null ? Map.of() : new LinkedHashMap<>(source);
    }

    private void validateFrozenInputOrLegacyResources(AnalysisSession session) {
        if (session.getInspectionSnapshot() != null) {
            validateSnapshotIdentity(session);
            return;
        }
        var context = session.getContext();
        var planogram = planogramService.getPlanogramById(context.getPlanogramId());
        if (!java.util.Objects.equals(planogram.getStoreId(), context.getStoreId())
                || !isActiveStoreInOrganization(context.getStoreId(), context.getOrgId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Inspection resource is not assigned to this organization");
        }
    }

    private void validateSnapshotIdentity(AnalysisSession session) {
        var context = session.getContext();
        var snapshot = session.getInspectionSnapshot();
        if (snapshot == null || !"inspection-snapshot-v1".equals(snapshot.getSnapshotVersion())
                || !java.util.Objects.equals(context.getStoreId(), snapshot.getStoreId())
                || !java.util.Objects.equals(context.getPlanogramId(), snapshot.getPlanogramId())
                || snapshot.getCapturedAt() == null || snapshot.getProducts() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inspection snapshot is invalid");
        }
    }

    private AnalysisSession findSessionInCurrentOrganization(String sessionId) {
        return sessionRepository.findBySessionIdAndContextOrgId(sessionId, currentOrgId())
                .orElseThrow(this::inspectionNotFound);
    }

    private ResponseStatusException inspectionNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Inspection session not found");
    }

    private boolean isActiveStoreInOrganization(String storeId, String orgId) {
        return storeRepository.findByStoreIdAndOrgId(storeId, orgId)
                .map(store -> Boolean.TRUE.equals(store.getIsActive()))
                .orElse(false);
    }

    private String currentOrgId() {
        String orgId = TenantContext.getTenantId();
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)
                || authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated organization is required");
        }
        return orgId;
    }
}
