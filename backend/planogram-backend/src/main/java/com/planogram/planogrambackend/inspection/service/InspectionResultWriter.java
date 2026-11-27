package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.Set;

@RequiredArgsConstructor
final class InspectionResultWriter {
    private final AnalysisSessionRepository sessionRepository;
    private final InspectionAccess access;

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
        AnalysisSession session = access.findSessionInCurrentOrganization(request.getSessionId());
        var context = session.getContext();
        if (context == null || !access.currentOrgId().equals(context.getOrgId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inspection session not found");
        }
        if (!"COMPLETED".equals(request.getStatus()) && !"FAILED".equals(request.getStatus())
                && !"PROCESSING".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Callback status must be PROCESSING, COMPLETED or FAILED");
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
        access.validateFrozenInputOrLegacyResources(session);
        if ("PROCESSING".equals(request.getStatus())) {
            session.setStatus("PROCESSING");
            sessionRepository.save(session);
            return;
        }

        if ("COMPLETED".equals(request.getStatus()) && (request.getComplianceResult() == null
                || request.getComplianceResult().getModelVersion() == null
                || !java.util.Set.of("quantity-presence-v1", "block-compliance-v2", "planogram-compliance-v3", "planogram-audit-v4")
                        .contains(request.getComplianceResult().getModelVersion()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An authoritative compliance snapshot is required");
        }
        if ("COMPLETED".equals(request.getStatus())
                && java.util.Set.of("block-compliance-v2", "planogram-compliance-v3", "planogram-audit-v4")
                        .contains(request.getComplianceResult().getModelVersion())
                && (request.getComplianceResult().getComparatorVersion() == null
                    || request.getComplianceResult().getBlockComplianceStatus() == null
                    || request.getComplianceResult().getExpectedBlocks() == null
                    || request.getComplianceResult().getObservedBlocks() == null
                    || request.getComplianceResult().getMatchedBlocks() == null
                    || request.getComplianceResult().getEvaluationLimitations() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A complete block compliance snapshot is required");
        }
        if ("COMPLETED".equals(request.getStatus())
                && "planogram-compliance-v3".equals(request.getComplianceResult().getModelVersion())) {
            var result = request.getComplianceResult();
            boolean available = "AVAILABLE".equals(result.getPlanogramComplianceStatus());
            boolean unavailable = "UNAVAILABLE".equals(result.getPlanogramComplianceStatus());
            Double score = result.getPlanogramComplianceScore();
            if ((!available && !unavailable)
                    || !"FACING_PLACEMENT".equals(result.getScoreScope())
                    || (result.getEvaluationCoverage() != null
                        && (!Double.isFinite(result.getEvaluationCoverage())
                            || result.getEvaluationCoverage() < 0 || result.getEvaluationCoverage() > 100))
                    || (available && (score == null || !Double.isFinite(score) || score < 0 || score > 100
                        || result.getEvaluationCoverage() == null || result.getEvaluationCoverage() != 100
                        || !"AVAILABLE".equals(result.getBlockComplianceStatus())
                        || result.getExpectedFacings() == null || result.getExpectedFacings() <= 0
                        || result.getCorrectFacings() == null || result.getCorrectFacings() < 0
                        || result.getCorrectFacings() > result.getExpectedFacings()
                        || Math.abs(score - 100.0 * result.getCorrectFacings() / result.getExpectedFacings()) > 0.000001))
                    || (unavailable && score != null)
                    || !java.util.Objects.equals(score, request.getTotalComplianceScore())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid facing compliance snapshot");
            }
        }
        if ("COMPLETED".equals(request.getStatus())
                && "planogram-audit-v4".equals(request.getComplianceResult().getModelVersion())) {
            AuditSnapshotValidator.validate(request, session.getInspectionSnapshot());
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
}
