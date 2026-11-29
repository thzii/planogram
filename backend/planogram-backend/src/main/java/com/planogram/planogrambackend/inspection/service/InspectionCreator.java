package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import com.planogram.planogrambackend.inspection.dto.event.InspectionRequestEvent;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import java.time.Instant;
import java.util.UUID;

@RequiredArgsConstructor
final class InspectionCreator {
    private final AnalysisSessionRepository sessionRepository;
    private final InspectionProducer inspectionProducer;
    private final PlanogramService planogramService;
    private final StoreAccessService storeAccessService;
    private final InspectionAccess access;
    private final InspectionSnapshotFactory snapshots;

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
                || !access.isActiveStoreInOrganization(request.getStoreId(), currentOrgId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store must match the organization's planogram");
        }
        SessionContext context = new SessionContext(currentOrgId, currentUserId, request.getStoreId(), request.getPlanogramId());
        Instant capturedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        if (Boolean.TRUE.equals(request.getEmptyShelfConfirmed()) && !Boolean.TRUE.equals(request.getFullShelfConfirmed())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirm full shelf scope before confirming an empty shelf");
        }
        InspectionSnapshot inspectionSnapshot = snapshots.captureSnapshot(planogram, store, capturedAt);
        if (request.getShelfGeometry() != null) {
            inspectionSnapshot.setShelfGeometry(request.getShelfGeometry().validatedCopy());
        }
        inspectionSnapshot.setCaptureEvidence(new InspectionSnapshot.CaptureEvidence(
                Boolean.TRUE.equals(request.getFullShelfConfirmed()), Boolean.TRUE.equals(request.getEmptyShelfConfirmed()),
                "INSPECTOR_CONFIRMATION", currentUserId, capturedAt));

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
}
