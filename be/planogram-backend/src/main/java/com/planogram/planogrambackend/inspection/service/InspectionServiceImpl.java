package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.dto.event.InspectionRequestEvent;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.repository.OrganizationStoreRepository;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InspectionServiceImpl implements InspectionService {

    private final AnalysisSessionRepository sessionRepository;
    private final InspectionProducer inspectionProducer;
    private final PlanogramService planogramService;
    private final OrganizationStoreRepository organizationStoreRepository;
    private final PlanogramRepository planogramRepository;
    private final StoreRepository storeRepository;

    @Override
    @Transactional
    public AnalysisSession createAnalysisSession(AnalyzeRequest request) {

        String currentOrgId = currentOrgId();
        String currentUserId = SecurityContextHolder.getContext().getAuthentication().getName();
        if (request == null || request.getPlanogramId() == null || request.getPlanogramId().isBlank()
                || request.getOriginalImageUrl() == null || request.getOriginalImageUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Planogram and image are required");
        }
        var planogram = planogramService.getPlanogramById(request.getPlanogramId());
        com.planogram.planogrambackend.media.service.MediaAccess.requireOwnedUrl(request.getOriginalImageUrl());
        if (!java.util.Objects.equals(planogram.getStoreId(), request.getStoreId())
                || !organizationStoreRepository.existsByOrgIdAndStoreIdAndIsActiveTrue(currentOrgId, request.getStoreId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store must match the organization's planogram");
        }
        SessionContext context = new SessionContext(currentOrgId, currentUserId, request.getStoreId(), request.getPlanogramId());

        MediaAsset media = new MediaAsset();
        media.setOriginalImageUrl(request.getOriginalImageUrl());

        AnalysisSession session = new AnalysisSession();
        session.setSessionId(UUID.randomUUID().toString());
        session.setContext(context);
        session.setMediaAsset(media);
        session.setZoneX1(request.getZoneX1());
        session.setZoneY1(request.getZoneY1());
        session.setZoneX2(request.getZoneX2());
        session.setZoneY2(request.getZoneY2());
        session.setStatus("PENDING");
        session.setCreatedAt(Instant.now());

        session = sessionRepository.save(session);
        InspectionRequestEvent event = InspectionRequestEvent.builder()
                .sessionId(session.getSessionId())
                .orgId(currentOrgId)
                .planogramId(request.getPlanogramId())
                .storeId(request.getStoreId())
                .originalImageUrl(request.getOriginalImageUrl())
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
        var planogram = planogramService.getPlanogramById(context.getPlanogramId());
        if (!java.util.Objects.equals(planogram.getStoreId(), context.getStoreId())
                || !organizationStoreRepository.existsByOrgIdAndStoreIdAndIsActiveTrue(
                        context.getOrgId(), context.getStoreId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Inspection resource is not assigned to this organization");
        }
        if ("COMPLETED".equals(request.getStatus()) && (request.getComplianceResult() == null
                || !"quantity-presence-v1".equals(request.getComplianceResult().getModelVersion()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An authoritative compliance snapshot is required");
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
        String orgId = currentOrgId();
        AnalysisSession session = findSessionInCurrentOrganization(sessionId);
        var context = session.getContext();
        if (context == null || !orgId.equals(context.getOrgId())
                || context.getStoreId() == null || context.getStoreId().isBlank()
                || context.getPlanogramId() == null || context.getPlanogramId().isBlank()) {
            throw inspectionNotFound();
        }
        var planogram = planogramRepository.findByPlanogramIdAndOrgId(context.getPlanogramId(), orgId)
                .orElseThrow(this::inspectionNotFound);
        if (!orgId.equals(planogram.getOrgId()) || !context.getStoreId().equals(planogram.getStoreId())
                || !organizationStoreRepository.existsByOrgIdAndStoreIdAndIsActiveTrue(orgId, context.getStoreId())
                || storeRepository.findByStoreId(context.getStoreId()).isEmpty()) {
            throw inspectionNotFound();
        }
        return session;
    }

    private AnalysisSession findSessionInCurrentOrganization(String sessionId) {
        return sessionRepository.findBySessionIdAndContextOrgId(sessionId, currentOrgId())
                .orElseThrow(this::inspectionNotFound);
    }

    private ResponseStatusException inspectionNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Inspection session not found");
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
