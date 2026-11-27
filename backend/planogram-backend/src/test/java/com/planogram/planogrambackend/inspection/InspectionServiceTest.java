package com.planogram.planogrambackend.inspection;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.ComplianceResult;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import com.planogram.planogrambackend.inspection.service.InspectionProducer;
import com.planogram.planogrambackend.inspection.service.InspectionServiceImpl;
import com.planogram.planogrambackend.inspection.mapper.InspectionMapper;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramLayoutResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramProductResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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
    private StoreAccessService access;
    private Store planogramStore;
    private PlanogramResponse planogramResponse;

    @BeforeEach void setup() {
        repository = mock(AnalysisSessionRepository.class);
        PlanogramService planograms = mock(PlanogramService.class);
        planogramResponse = new PlanogramResponse();
        planogramResponse.setPlanogramId("planogram");
        planogramResponse.setStoreId("store");
        planogramResponse.setCode("PG-OLD");
        planogramResponse.setName("Frozen planogram");
        planogramResponse.setStatus("ACTIVE");
        planogramResponse.setValidFrom(java.time.LocalDate.now().minusDays(1));
        planogramResponse.setValidTo(java.time.LocalDate.now().plusDays(1));
        PlanogramLayoutResponse layout = new PlanogramLayoutResponse();layout.setRows(1);layout.setColumns(1);
        planogramResponse.setLayout(layout);
        PlanogramProductResponse product = new PlanogramProductResponse();
        product.setPlanogramProductId("block-1");product.setProductId("product-1");
        product.setSkuCode("SKU-OLD");product.setProductName("Frozen product");
        product.setExpectedRow(1);product.setExpectedOrder(1);product.setExpectedQuantity(2);
        planogramResponse.setProducts(List.of(product));
        when(planograms.getPlanogramById("planogram")).thenReturn(planogramResponse);
        PlanogramRepository planogramRepository = mock(PlanogramRepository.class);
        Planogram entity = new Planogram();
        planogramStore = new Store();planogramStore.setStoreId("store");planogramStore.setOrgId("org-a");
        planogramStore.setStoreCode("STORE-OLD");planogramStore.setStoreName("Frozen store");
        planogramStore.setIsActive(true);
        entity.setPlanogramId("planogram");entity.setStore(planogramStore);
        when(planogramRepository.findByPlanogramIdAndStoreOrgId("planogram", "org-a")).thenReturn(Optional.of(entity));
        StoreRepository stores = mock(StoreRepository.class);
        when(stores.findByStoreIdAndOrgId("store", "org-a")).thenReturn(Optional.of(planogramStore));
        access = mock(StoreAccessService.class);
        when(access.currentOrganizationId()).thenReturn("org-a");
        when(access.currentUserId()).thenReturn("user-id");
        when(access.requireAccessibleStore("store", true)).thenReturn(planogramStore);
        producer = mock(InspectionProducer.class);
        service = new InspectionServiceImpl(repository, producer, planograms, planogramRepository, stores, access);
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
                        && event.getInspectionSnapshot() == created.getInspectionSnapshot()
                        && request.getOriginalImageUrl().equals(event.getOriginalImageUrl())));
        assertEquals("PENDING", created.getStatus());
        assertEquals("PENDING", Mappers.getMapper(InspectionMapper.class).toAnalyzeResponse(created).getStatus());
        assertEquals("PENDING", Mappers.getMapper(InspectionMapper.class).toSessionResultResponse(created).getStatus());
        assertNull(created.getCompletedAt());
        assertEquals("user-id", created.getContext().getUserId());
        assertEquals("inspection-snapshot-v1", created.getInspectionSnapshot().getSnapshotVersion());
        assertEquals("Frozen store", created.getInspectionSnapshot().getStoreName());
        assertEquals("Frozen planogram", created.getInspectionSnapshot().getPlanogramName());
        assertEquals("SKU-OLD", created.getInspectionSnapshot().getProducts().getFirst().getSkuCode());
        assertEquals(created.getCreatedAt(), created.getInspectionSnapshot().getCapturedAt());
        assertSame(created.getInspectionSnapshot(),
                Mappers.getMapper(InspectionMapper.class).toSessionResultResponse(created).getInspectionSnapshot());
    }

    @Test void inactivePlanogramCannotStartANewInspection() {
        authenticateReader();
        planogramResponse.setStatus("INACTIVE");
        AnalyzeRequest request = new AnalyzeRequest();
        request.setPlanogramId("planogram"); request.setStoreId("store");
        request.setOriginalImageUrl("/api/media/files/org-a/inspections/11111111-1111-4111-8111-111111111111.png");

        var error = assertThrows(com.planogram.planogrambackend.common.error.ApiException.class,
                () -> service.createAnalysisSession(request));

        assertEquals("PLANOGRAM_NOT_ACTIVE", error.getCode());
        verify(repository, never()).save(any());
        verifyNoInteractions(producer);
    }

    @Test void activePlanogramBeforeValidFromCannotStartANewInspection() {
        authenticateReader();
        planogramResponse.setValidFrom(java.time.LocalDate.now().plusDays(1));
        AnalyzeRequest request = validAnalyzeRequest();

        var error = assertThrows(com.planogram.planogrambackend.common.error.ApiException.class,
                () -> service.createAnalysisSession(request));

        assertEquals("PLANOGRAM_NOT_ACTIVE", error.getCode());
        verify(repository, never()).save(any());
        verifyNoInteractions(producer);
    }

    @Test void activePlanogramAfterValidToCannotStartANewInspection() {
        authenticateReader();
        planogramResponse.setValidTo(java.time.LocalDate.now().minusDays(1));
        AnalyzeRequest request = validAnalyzeRequest();

        var error = assertThrows(com.planogram.planogrambackend.common.error.ApiException.class,
                () -> service.createAnalysisSession(request));

        assertEquals("PLANOGRAM_NOT_ACTIVE", error.getCode());
        verify(repository, never()).save(any());
        verifyNoInteractions(producer);
    }

    @Test void productPlanogramAndStoreChangesDoNotMutateCreatedSnapshot() {
        authenticateReader();
        AnalyzeRequest request = new AnalyzeRequest();
        request.setPlanogramId("planogram");request.setStoreId("store");
        request.setOriginalImageUrl("/api/media/files/org-a/inspections/11111111-1111-4111-8111-111111111111.png");
        when(repository.save(any(AnalysisSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        AnalysisSession created = service.createAnalysisSession(request);

        planogramStore.setStoreName("Renamed store");
        planogramResponse.setName("Edited planogram");
        planogramResponse.setStatus("INACTIVE");
        planogramResponse.getProducts().getFirst().setSkuCode("SKU-NEW");
        planogramResponse.getProducts().getFirst().setProductName("Edited product");

        assertEquals("Frozen store", created.getInspectionSnapshot().getStoreName());
        assertEquals("Frozen planogram", created.getInspectionSnapshot().getPlanogramName());
        assertEquals("ACTIVE", created.getInspectionSnapshot().getPlanogramStatus());
        assertEquals("SKU-OLD", created.getInspectionSnapshot().getProducts().getFirst().getSkuCode());
        assertEquals("Frozen product", created.getInspectionSnapshot().getProducts().getFirst().getProductName());
    }

    @Test
    void unassignedStaffCannotCreateInspection() {
        authenticateReader();
        AnalyzeRequest request = new AnalyzeRequest();
        request.setPlanogramId("planogram");
        request.setStoreId("store");
        request.setOriginalImageUrl("/api/media/files/org-a/inspections/11111111-1111-4111-8111-111111111111.png");
        when(access.requireAccessibleStore("store", true)).thenThrow(
                new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
                        "Store access is not allowed"));

        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.createAnalysisSession(request)).getStatusCode().value());
        verify(repository, never()).save(any());
        verifyNoInteractions(producer);
    }

    @Test
    void unassignedStaffCannotReadInspection() {
        authenticateReader();
        doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
                "Store access is not allowed")).when(access).assertCanAccessStore(planogramStore);

        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.getSessionById("session")).getStatusCode().value());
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

    private AnalyzeRequest validAnalyzeRequest() {
        AnalyzeRequest request = new AnalyzeRequest();
        request.setPlanogramId("planogram");
        request.setStoreId("store");
        request.setOriginalImageUrl("/api/media/files/org-a/inspections/11111111-1111-4111-8111-111111111111.png");
        return request;
    }

    @Test void captureConfirmationIsFrozenWithTheAuthenticatedActor() {
        authenticateReader();
        AnalyzeRequest request = validAnalyzeRequest();
        request.setFullShelfConfirmed(true);
        when(repository.save(any(AnalysisSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var created = service.createAnalysisSession(request);
        var evidence = created.getInspectionSnapshot().getCaptureEvidence();
        assertTrue(evidence.getFullShelfConfirmed());
        assertFalse(evidence.getEmptyShelfConfirmed());
        assertEquals("user-id", evidence.getConfirmedBy());
        assertEquals("INSPECTOR_CONFIRMATION", evidence.getSource());
        assertNotNull(evidence.getConfirmedAt());
        assertNotNull(created.getInspectionSnapshot().getCompliancePolicy());
    }

    @Test void emptyShelfConfirmationNeedsFullScopeConfirmation() {
        authenticateReader();
        AnalyzeRequest request = validAnalyzeRequest();
        request.setEmptyShelfConfirmed(true);
        assertThrows(ResponseStatusException.class, () -> service.createAnalysisSession(request));
        verify(repository, never()).save(any());
    }

    @Test void workerStartMarksSessionProcessingWithoutCreatingAResult() {
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("PROCESSING");
        service.updateSessionWithAiResult(request);
        assertEquals("PROCESSING", session.getStatus());
        assertNull(session.getCompletedAt());
        assertNull(session.getComplianceResult());
        verify(repository).save(session);
    }

    @Test void lateWorkerStartDoesNotOverwriteCompletedSession() {
        session.setStatus("COMPLETED");
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("PROCESSING");
        service.updateSessionWithAiResult(request);
        assertEquals("COMPLETED", session.getStatus());
        verify(repository, never()).save(any());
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

    @Test void blockComparisonSnapshotIsPersistedWithoutRecalculation() {
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("COMPLETED");
        request.setTotalComplianceScore(100.0);
        ComplianceResult comparison = new ComplianceResult();
        comparison.setModelVersion("block-compliance-v2");
        comparison.setComparatorVersion("2.0.0");
        comparison.setBlockComplianceStatus("AVAILABLE");
        comparison.setBlockComplianceScore(100.0);
        comparison.setEvaluationLimitations(List.of());
        ComplianceResult.ExpectedBlockResult expected = new ComplianceResult.ExpectedBlockResult();
        expected.setExpectedBlockId("block-1");
        expected.setProductId("product-1");
        expected.setStatus("CORRECT");
        expected.setEvaluable(true);
        comparison.setExpectedBlocks(List.of(expected));
        comparison.setObservedBlocks(List.of());
        comparison.setMatchedBlocks(List.of());
        request.setComplianceResult(comparison);

        service.updateSessionWithAiResult(request);

        verify(repository).save(session);
        var response = Mappers.getMapper(InspectionMapper.class).toSessionResultResponse(session);
        assertSame(comparison, response.getComplianceResult());
        assertEquals("2.0.0", response.getComplianceResult().getComparatorVersion());
        assertEquals("block-1", response.getComplianceResult().getExpectedBlocks().getFirst().getExpectedBlockId());
    }

    private AiResultRequest facingCallback() {
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        request.setStatus("COMPLETED");
        request.setTotalComplianceScore(25.0);
        ComplianceResult result = new ComplianceResult();
        result.setModelVersion("planogram-compliance-v3");
        result.setComparatorVersion("3.0.0");
        result.setScoreScope("FACING_PLACEMENT");
        result.setBlockComplianceStatus("AVAILABLE");
        result.setBlockComplianceScore(100.0);
        result.setPlanogramComplianceStatus("AVAILABLE");
        result.setPlanogramComplianceScore(25.0);
        result.setExpectedFacings(4);
        result.setCorrectFacings(1);
        result.setEvaluationCoverage(100.0);
        result.setExpectedBlocks(List.of());
        result.setObservedBlocks(List.of());
        result.setMatchedBlocks(List.of());
        result.setEvaluationLimitations(List.of());
        request.setComplianceResult(result);
        return request;
    }

    @Test void facingScoreIsPersistedSeparatelyFromPlacementScore() {
        AiResultRequest request = facingCallback();
        service.updateSessionWithAiResult(request);
        verify(repository).save(session);
        assertEquals(25.0, session.getTotalComplianceScore());
        assertEquals(100.0, session.getComplianceResult().getBlockComplianceScore());
        assertEquals(1, session.getComplianceResult().getCorrectFacings());
    }

    @Test void partialFacingEvaluationPersistsWithoutAnOverallScore() {
        AiResultRequest request = facingCallback();
        request.setTotalComplianceScore(null);
        request.getComplianceResult().setBlockComplianceStatus("PARTIAL");
        request.getComplianceResult().setPlanogramComplianceStatus("UNAVAILABLE");
        request.getComplianceResult().setPlanogramComplianceScore(null);
        request.getComplianceResult().setEvaluationCoverage(50.0);
        service.updateSessionWithAiResult(request);
        verify(repository).save(session);
        assertNull(session.getTotalComplianceScore());
    }

    @Test void partialEvaluationCannotPublishACompleteFacingScore() {
        AiResultRequest request = facingCallback();
        request.getComplianceResult().setEvaluationCoverage(50.0);
        assertThrows(ResponseStatusException.class, () -> service.updateSessionWithAiResult(request));
        verify(repository, never()).save(any());
    }

    @Test void facingScoreMustAgreeWithCountsAndTopLevelScore() {
        AiResultRequest request = facingCallback();
        request.getComplianceResult().setCorrectFacings(3);
        assertThrows(ResponseStatusException.class, () -> service.updateSessionWithAiResult(request));
        request.getComplianceResult().setCorrectFacings(1);
        request.setTotalComplianceScore(100.0);
        assertThrows(ResponseStatusException.class, () -> service.updateSessionWithAiResult(request));
        verify(repository, never()).save(any());
    }

    @Test void callbackUsesFrozenSnapshotAfterCurrentPlanogramChanges() {
        InspectionSnapshot snapshot = new InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");snapshot.setCapturedAt(java.time.Instant.now());
        snapshot.setStoreId("store");snapshot.setPlanogramId("planogram");snapshot.setProducts(List.of());
        session.setInspectionSnapshot(snapshot);
        AiResultRequest request = new AiResultRequest();request.setSessionId("session");request.setStatus("COMPLETED");
        ComplianceResult result = new ComplianceResult();result.setModelVersion("quantity-presence-v1");
        request.setComplianceResult(result);

        service.updateSessionWithAiResult(request);

        verify(repository).save(session);
        assertEquals("COMPLETED", session.getStatus());
    }

    @Test void failedInspectionRetainsFrozenMetadataAndFailureReason() {
        InspectionSnapshot snapshot = new InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");snapshot.setCapturedAt(java.time.Instant.now());
        snapshot.setStoreId("store");snapshot.setStoreName("Frozen store");
        snapshot.setPlanogramId("planogram");snapshot.setPlanogramName("Frozen planogram");snapshot.setProducts(List.of());
        session.setInspectionSnapshot(snapshot);
        AiResultRequest request = new AiResultRequest();request.setSessionId("session");request.setStatus("FAILED");
        request.setFailureReason("Image decode failed");

        service.updateSessionWithAiResult(request);

        assertSame(snapshot, session.getInspectionSnapshot());
        assertEquals("Frozen store", session.getInspectionSnapshot().getStoreName());
        assertEquals("FAILED", session.getStatus());
        assertEquals("Image decode failed", session.getFailureReason());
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
