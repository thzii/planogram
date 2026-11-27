package com.planogram.planogrambackend.inspection;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.ComplianceResult;
import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import com.planogram.planogrambackend.inspection.service.InspectionProducer;
import com.planogram.planogrambackend.inspection.service.InspectionServiceImpl;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InspectionHistoryServiceTest {
    private AnalysisSessionRepository repository;
    private StoreAccessService storeAccess;
    private InspectionServiceImpl service;

    @BeforeEach
    void setup() {
        repository = mock(AnalysisSessionRepository.class);
        storeAccess = mock(StoreAccessService.class);
        service = new InspectionServiceImpl(repository, mock(InspectionProducer.class), mock(PlanogramService.class),
                mock(PlanogramRepository.class), mock(StoreRepository.class), storeAccess);
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        when(storeAccess.getAccessibleStoreIds()).thenReturn(List.of("store-a", "store-b"));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void mapsImmutableSnapshotAndV2ScoresWithoutHeavyPayload() {
        AnalysisSession session = snapshotSession("session-v2", "store-a", "planogram-a");
        ComplianceResult result = new ComplianceResult();
        result.setModelVersion("block-compliance-v2");
        result.setComparatorVersion("2.0.0");
        result.setBlockComplianceStatus("AVAILABLE");
        result.setBlockComplianceScore(82.5);
        result.setQuantityScore(90.0);
        session.setComplianceResult(result);
        when(repository.findHistory(eq("org-a"), eq(List.of("store-a", "store-b")), isNull(), isNull(),
                eq("COMPLETED"), isNull(), isNull(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(session), PageRequest.of(0, 20), 1));

        var response = service.getHistory(0, 20, null, null, "completed", null, null);

        assertEquals(1, response.getTotalElements());
        var item = response.getContent().getFirst();
        assertEquals("Frozen store", item.getStoreName());
        assertEquals("Frozen planogram", item.getPlanogramName());
        assertEquals("Zone A", item.getZoneName());
        assertEquals(82.5, item.getBlockComplianceScore());
        assertNull(item.getPlanogramComplianceScore());
        assertEquals(90.0, item.getQuantityScore());
        assertEquals("2.0.0", item.getComparatorVersion());
    }

    @Test
    void historyKeepsFacingAndPlacementScoresSeparate() {
        AnalysisSession session = snapshotSession("session-v3", "store-a", "planogram-a");
        ComplianceResult result = new ComplianceResult();
        result.setModelVersion("planogram-compliance-v3");
        result.setBlockComplianceStatus("AVAILABLE");
        result.setBlockComplianceScore(100.0);
        result.setPlanogramComplianceStatus("AVAILABLE");
        result.setPlanogramComplianceScore(25.0);
        session.setComplianceResult(result);
        when(repository.findHistory(anyString(), anyCollection(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(session), PageRequest.of(0, 10), 1));
        var item = service.getHistory(0, 10, null, null, null, null, null).getContent().getFirst();
        assertEquals(25.0, item.getPlanogramComplianceScore());
        assertEquals(100.0, item.getBlockComplianceScore());
        result.setPlanogramComplianceStatus("UNAVAILABLE");
        assertNull(service.getHistory(0, 10, null, null, null, null, null)
                .getContent().getFirst().getPlanogramComplianceScore());
    }

    @Test
    void legacyQuantityScoreIsNeverPresentedAsBlockCompliance() {
        AnalysisSession session = new AnalysisSession();
        session.setSessionId("legacy");
        session.setStatus("COMPLETED");
        session.setContext(new SessionContext("org-a", "user", "store-a", "planogram-a"));
        ComplianceResult result = new ComplianceResult();
        result.setModelVersion("quantity-presence-v1");
        result.setQuantityScore(75.0);
        result.setBlockComplianceScore(75.0);
        session.setComplianceResult(result);
        when(repository.findHistory(anyString(), anyCollection(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(session), PageRequest.of(0, 10), 1));

        var item = service.getHistory(0, 10, null, null, null, null, null).getContent().getFirst();

        assertNull(item.getBlockComplianceScore());
        assertEquals(75.0, item.getQuantityScore());
        assertNull(item.getStoreName());
        assertEquals("store-a", item.getStoreId());
    }

    @Test
    void unavailableV2ScoreStaysNullAndFailedReasonIsPreserved() {
        AnalysisSession session = snapshotSession("failed", "store-a", "planogram-a");
        session.setStatus("FAILED");
        session.setFailureReason("Model could not process image");
        ComplianceResult result = new ComplianceResult();
        result.setModelVersion("block-compliance-v2");
        result.setBlockComplianceStatus("UNAVAILABLE");
        result.setBlockComplianceScore(0.0);
        session.setComplianceResult(result);
        when(repository.findHistory(anyString(), anyCollection(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of(session), PageRequest.of(0, 10), 1));

        var item = service.getHistory(0, 10, null, null, null, null, null).getContent().getFirst();

        assertNull(item.getBlockComplianceScore());
        assertEquals("Model could not process image", item.getFailureReason());
    }

    @Test
    void combinesFiltersAndRejectsUnauthorizedStoreBeforeMongoQuery() {
        Instant from = Instant.parse("2026-10-01T00:00:00Z");
        Instant to = Instant.parse("2026-10-11T23:59:59Z");
        when(repository.findHistory("org-a", List.of("store-a", "store-b"), "store-a", "planogram-a",
                "PROCESSING", from, to, 2, 5))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        var page = service.getHistory(2, 5, "store-a", "planogram-a", "processing", from, to);

        assertTrue(page.getContent().isEmpty());
        assertEquals(0, page.getTotalElements());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.getHistory(0, 10, "store-foreign", null, null, null, null))
                .getStatusCode().value());
        verify(repository, never()).findHistory(anyString(), anyCollection(), eq("store-foreign"), any(), any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void validatesPaginationStatusAndDateRange() {
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.getHistory(-1, 20, null, null, null, null, null)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.getHistory(0, 101, null, null, null, null, null)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.getHistory(0, 20, null, null, "UNKNOWN", null, null)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.getHistory(0, 20, null, null, null, Instant.MAX, Instant.MIN)).getStatusCode().value());
        verifyNoInteractions(repository);
    }

    private AnalysisSession snapshotSession(String sessionId, String storeId, String planogramId) {
        AnalysisSession session = new AnalysisSession();
        session.setSessionId(sessionId);
        session.setStatus("COMPLETED");
        session.setCreatedAt(Instant.parse("2026-10-10T10:00:00Z"));
        session.setContext(new SessionContext("org-a", "user", storeId, planogramId));
        InspectionSnapshot snapshot = new InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");
        snapshot.setStoreId(storeId);
        snapshot.setStoreName("Frozen store");
        snapshot.setPlanogramId(planogramId);
        snapshot.setPlanogramName("Frozen planogram");
        snapshot.setZoneName("Zone A");
        session.setInspectionSnapshot(snapshot);
        return session;
    }
}
