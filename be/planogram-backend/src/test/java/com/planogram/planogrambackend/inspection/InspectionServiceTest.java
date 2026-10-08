package com.planogram.planogrambackend.inspection;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.ComplianceResult;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import com.planogram.planogrambackend.inspection.service.InspectionProducer;
import com.planogram.planogrambackend.inspection.service.InspectionServiceImpl;
import com.planogram.planogrambackend.inspection.mapper.InspectionMapper;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.planogram.planogrambackend.store.repository.OrganizationStoreRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InspectionServiceTest {
    private AnalysisSessionRepository repository;
    private InspectionServiceImpl service;
    private AnalysisSession session;
    private InspectionProducer producer;

    @BeforeEach void setup() {
        repository = mock(AnalysisSessionRepository.class);
        PlanogramService planograms = mock(PlanogramService.class);
        OrganizationStoreRepository assignments = mock(OrganizationStoreRepository.class);
        PlanogramResponse planogram = new PlanogramResponse();
        planogram.setPlanogramId("planogram");
        planogram.setStoreId("store");
        when(planograms.getPlanogramById("planogram")).thenReturn(planogram);
        when(assignments.existsByOrgIdAndStoreIdAndIsActiveTrue("org-a", "store")).thenReturn(true);
        PlanogramRepository planogramRepository = mock(PlanogramRepository.class);
        Planogram entity = new Planogram();
        entity.setPlanogramId("planogram");entity.setOrgId("org-a");entity.setStoreId("store");
        when(planogramRepository.findByPlanogramIdAndOrgId("planogram", "org-a")).thenReturn(Optional.of(entity));
        StoreRepository stores = mock(StoreRepository.class);
        when(stores.findByStoreId("store")).thenReturn(Optional.of(new Store()));
        producer = mock(InspectionProducer.class);
        service = new InspectionServiceImpl(repository, producer, planograms, assignments,
                planogramRepository, stores);
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new AiWorkerAuthenticationToken("user"));
        session = new AnalysisSession();
        session.setSessionId("session");
        session.setStatus("PENDING");
        session.setContext(new SessionContext("org-a", "user", "store", "planogram"));
        when(repository.findBySessionIdAndContextOrgId("session", "org-a")).thenReturn(Optional.of(session));
    }

    @AfterEach void cleanup() { TenantContext.clear(); SecurityContextHolder.clearContext(); }

    @Test void creationPersistsPendingBeforePublishingAndReturnsPending() {
        authenticateReader();
        AnalyzeRequest request = new AnalyzeRequest();
        request.setPlanogramId("planogram");
        request.setStoreId("store");
        request.setOriginalImageUrl("/api/media/files/org-a/inspections/11111111-1111-4111-8111-111111111111.png");
        when(repository.save(any(AnalysisSession.class))).thenAnswer(invocation -> {
            AnalysisSession saved = invocation.getArgument(0);
            assertEquals("PENDING", saved.getStatus());
            return saved;
        });

        AnalysisSession created = service.createAnalysisSession(request);
        var order = inOrder(repository, producer);
        order.verify(repository).save(created);
        order.verify(producer).sendAnalysisRequest(argThat(event ->
                created.getSessionId().equals(event.getSessionId())
                        && "org-a".equals(event.getOrgId())
                        && "planogram".equals(event.getPlanogramId())
                        && "store".equals(event.getStoreId())
                        && request.getOriginalImageUrl().equals(event.getOriginalImageUrl())));
        assertEquals("PENDING", created.getStatus());
        assertEquals("PENDING", Mappers.getMapper(InspectionMapper.class).toAnalyzeResponse(created).getStatus());
        assertEquals("PENDING", Mappers.getMapper(InspectionMapper.class).toSessionResultResponse(created).getStatus());
        assertNull(created.getCompletedAt());
    }

    @Test void lookupIsScopedToAuthenticatedOrganization() {
        authenticateReader();
        assertSame(session, service.getSessionById("session"));
        verify(repository).findBySessionIdAndContextOrgId("session", "org-a");
        verify(repository, never()).findBySessionId(anyString());
    }

    @Test void otherOrganizationCannotReadOrUpdateSession() {
        authenticateReader();
        TenantContext.setTenantId("org-b");
        when(repository.findBySessionIdAndContextOrgId("session", "org-b")).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> service.getSessionById("session"));
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("FAILED");
        SecurityContextHolder.getContext().setAuthentication(new AiWorkerAuthenticationToken("user"));
        assertThrows(ResponseStatusException.class, () -> service.updateSessionWithAiResult(request));
        verify(repository, never()).save(any());
    }

    @Test void missingTenantNeverQueriesRepository() {
        authenticateReader();
        TenantContext.clear();
        assertThrows(ResponseStatusException.class, () -> service.getSessionById("session"));
        verifyNoInteractions(repository);
    }

    private void authenticateReader() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", null, List.of(new SimpleGrantedAuthority("ROLE_FIELD_AGENT"))));
    }

    @Test void legacyRecognitionOnlyCallbackCannotCompleteSession() {
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("COMPLETED");
        request.setTotalComplianceScore(100.0);
        assertThrows(ResponseStatusException.class, () -> service.updateSessionWithAiResult(request));
        verify(repository, never()).save(any());
    }

    @Test void comparisonSnapshotAndRecognitionArePersistedAndReturnedSeparately() {
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("COMPLETED");
        ComplianceResult comparison = new ComplianceResult();
        comparison.setModelVersion("quantity-presence-v1");
        comparison.setQuantityScore(50.0);
        request.setComplianceResult(comparison);
        request.setTotalComplianceScore(50.0);
        request.setRecognitionScore(100.0);
        service.updateSessionWithAiResult(request);
        verify(repository).save(session);
        var response = Mappers.getMapper(InspectionMapper.class).toSessionResultResponse(session);
        assertSame(comparison, response.getComplianceResult());
        assertEquals(50.0, response.getTotalComplianceScore());
        assertEquals(100.0, response.getRecognitionScore());
        assertEquals("planogram", response.getContext().getPlanogramId());
        assertNotNull(response.getCompletedAt());
    }

    @Test void lostAcknowledgementRetryDoesNotOverwriteCompletedResult() {
        session.setStatus("COMPLETED");
        session.setAiModelVersion("YOLO26-DINOv2-Cosine-compliance-v1");
        session.setTotalComplianceScore(50.0);
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("FAILED");
        service.updateSessionWithAiResult(request);
        assertEquals("COMPLETED", session.getStatus());
        assertEquals("YOLO26-DINOv2-Cosine-compliance-v1", session.getAiModelVersion());
        assertEquals(50.0, session.getTotalComplianceScore());
        verify(repository, never()).save(any());
        authenticateReader();
        assertSame(session, service.getSessionById("session"));
        assertEquals("COMPLETED", Mappers.getMapper(InspectionMapper.class).toSessionResultResponse(session).getStatus());
    }

    @Test void inspectionCannotAttachAnotherOrganizationsManagedOriginal() {
        AnalyzeRequest request = new AnalyzeRequest();
        request.setPlanogramId("planogram");
        request.setStoreId("store");
        request.setOriginalImageUrl("/api/media/files/org-b/inspections/11111111-1111-4111-8111-111111111111.png");
        var error = assertThrows(ResponseStatusException.class, () -> service.createAnalysisSession(request));
        assertEquals(403, error.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test void callbackCannotAttachForeignManagedResultOrMutateSession() {
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("COMPLETED");
        ComplianceResult comparison = new ComplianceResult();
        comparison.setModelVersion("quantity-presence-v1");
        request.setComplianceResult(comparison);
        MediaAsset media = new MediaAsset();
        media.setResultImageUrl("/api/media/files/org-b/inspections/11111111-1111-4111-8111-111111111111.png");
        request.setMediaAsset(media);
        var error = assertThrows(ResponseStatusException.class, () -> service.updateSessionWithAiResult(request));
        assertEquals(403, error.getStatusCode().value());
        assertEquals("PENDING", session.getStatus());
        verify(repository, never()).save(any());
    }
}
