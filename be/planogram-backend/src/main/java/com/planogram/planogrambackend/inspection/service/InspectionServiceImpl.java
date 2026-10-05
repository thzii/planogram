package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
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

import java.time.Instant;
import java.util.Date;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InspectionServiceImpl implements InspectionService {

    private final AnalysisSessionRepository sessionRepository;
    private final InspectionProducer inspectionProducer;

    @Override
    @Transactional
    public AnalysisSession createAnalysisSession(AnalyzeRequest request) {

        String currentUserId = SecurityContextHolder.getContext().getAuthentication().getName();
        String currentOrgId = TenantContext.getTenantId();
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
        AnalysisSession session = sessionRepository.findBySessionId(request.getSessionId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy session: " + request.getSessionId()));
        String status = request.getStatus();
        if (status == null || !Set.of("COMPLETED", "FAILED").contains(status)) {
            throw new IllegalArgumentException("Invalid AI result status: " + status);
        }

        session.setStatus(status);
        session.setErrorMessage("FAILED".equals(status) ? request.getErrorMessage() : null);
        session.setAiModelVersion(request.getAiModelVersion());
        session.setProcessingTimeMs(request.getProcessingTimeMs());
        session.setTotalComplianceScore(request.getTotalComplianceScore());
        session.setComplianceGrade(request.getComplianceGrade());
        session.setTotalExpected(request.getTotalExpected());
        session.setTotalDetected(request.getTotalDetected());
        session.setCorrectCount(request.getCorrectCount());
        session.setMissingCount(request.getMissingCount());
        session.setMisplacedCount(request.getMisplacedCount());
        session.setUnknownCount(request.getUnknownCount());
        session.setCompletedAt(Instant.now());

        if (session.getMediaAsset() != null && request.getMediaAsset() != null) {
            session.getMediaAsset().setResultImageUrl(request.getMediaAsset().getResultImageUrl());
            session.getMediaAsset().setFileSize(request.getMediaAsset().getFileSize());
            session.getMediaAsset().setImageWidth(request.getMediaAsset().getImageWidth());
            session.getMediaAsset().setImageHeight(request.getMediaAsset().getImageHeight());
            session.getMediaAsset().setQualityWarnings(request.getMediaAsset().getQualityWarnings());
        }

        session.setDetectedObjects(request.getDetectedObjects());
        session.setComparisonResults(request.getComparisonResults());
        session.setSessionKpiResults(request.getSessionKpiResults());
        session.setMetricLogs(request.getMetricLogs());
        session.setBrandSummaryReports(request.getBrandSummaryReports());
        sessionRepository.save(session);
    }
    @Override
    public AnalysisSession getSessionById(String sessionId) {
        return sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Session với ID: " + sessionId));
    }
}
