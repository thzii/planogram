package com.planogram.planogrambackend.dashboard;

import com.planogram.planogrambackend.dashboard.repository.DashboardAggregation;
import com.planogram.planogrambackend.dashboard.repository.DashboardAggregationRepository;
import com.planogram.planogrambackend.dashboard.service.DashboardServiceImpl;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DashboardServiceTest {

    private DashboardAggregationRepository repository;
    private StoreAccessService storeAccessService;
    private DashboardServiceImpl service;

    @BeforeEach
    void setup() {
        repository = mock(DashboardAggregationRepository.class);
        storeAccessService = mock(StoreAccessService.class);
        service = new DashboardServiceImpl(repository, storeAccessService);
        when(storeAccessService.currentOrganizationId()).thenReturn("org-a");
        when(storeAccessService.getAccessibleStoreIds()).thenReturn(List.of("store-a", "store-b"));
    }

    @Test
    void scopesAggregationToOrganizationAccessibleStoresAndMapsMetrics() {
        Instant from = Instant.parse("2026-10-01T00:00:00Z");
        Instant to = Instant.parse("2026-10-12T00:00:00Z");
        DashboardAggregation aggregation = new DashboardAggregation(
                8, 4, 2, 1, 1, 82.75, 3, 1, 2, 1, 0,
                List.of(new DashboardAggregation.InspectionTrendRow("2026-10-10", 2)),
                List.of(new DashboardAggregation.ComplianceTrendRow("2026-10-10", 82.75, 2)),
                List.of(new DashboardAggregation.RecentInspectionRow(
                        "session-a", to, to, "COMPLETED", "store-a", "Frozen store",
                        "planogram-a", "Frozen planogram", "4.0.0", 82.75, "FAIL", false)),
                List.of(new DashboardAggregation.RecentStoreRow("store-a", "Frozen store", to, 5)));
        when(repository.aggregate("org-a", List.of("store-a", "store-b"), from, to, "Asia/Bangkok"))
                .thenReturn(aggregation);

        var response = service.getOverview(from, to, null, "Asia/Bangkok");

        assertEquals(8, response.totalInspections());
        assertEquals(4, response.completedInspections());
        assertEquals(2, response.pendingInspections());
        assertEquals(1, response.processingInspections());
        assertEquals(1, response.failedInspections());
        assertEquals(82.75, response.averagePlanogramComplianceScore());
        assertEquals(3, response.eligiblePlanogramComplianceSessions());
        assertEquals("Frozen store", response.recentInspections().getFirst().storeName());
        assertEquals("4.0.0", response.recentInspections().getFirst().comparatorVersion());
    }

    @Test
    void authorizedStoreFilterNarrowsAggregationAndUnauthorizedStoreIsRejected() {
        Instant from = Instant.parse("2026-10-01T00:00:00Z");
        Instant to = Instant.parse("2026-10-12T00:00:00Z");
        when(repository.aggregate("org-a", List.of("store-a"), from, to, "UTC"))
                .thenReturn(emptyAggregation());

        var response = service.getOverview(from, to, " store-a ", "UTC");

        assertEquals("store-a", response.storeId());
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.getOverview(from, to, "store-foreign", "UTC"));
        assertEquals(403, exception.getStatusCode().value());
        verify(repository, never()).aggregate(anyString(), eq(List.of("store-foreign")),
                any(), any(), anyString());
    }

    @Test
    void validatesDateRangeAndTimezoneBeforeQuery() {
        Instant from = Instant.parse("2026-10-12T00:00:00Z");
        Instant to = Instant.parse("2026-10-01T00:00:00Z");

        assertThrows(IllegalArgumentException.class,
                () -> service.getOverview(from, to, null, "UTC"));
        assertThrows(IllegalArgumentException.class,
                () -> service.getOverview(to, from, null, "not/a-zone"));
        assertThrows(IllegalArgumentException.class,
                () -> service.getOverview(Instant.parse("2024-01-01T00:00:00Z"), from, null, "UTC"));
        verifyNoInteractions(repository);
    }

    @Test
    void emptyAggregationPreservesNoDataAsNullInsteadOfZeroScore() {
        Instant from = Instant.parse("2026-10-01T00:00:00Z");
        Instant to = Instant.parse("2026-10-12T00:00:00Z");
        when(repository.aggregate(anyString(), anyList(), eq(from), eq(to), eq("UTC")))
                .thenReturn(emptyAggregation());

        var response = service.getOverview(from, to, null, null);

        assertEquals(0, response.totalInspections());
        assertNull(response.averagePlanogramComplianceScore());
        assertEquals(0, response.eligiblePlanogramComplianceSessions());
    }

    private DashboardAggregation emptyAggregation() {
        return new DashboardAggregation(0, 0, 0, 0, 0, null, 0, 0, 0, 0, 0,
                List.of(), List.of(), List.of(), List.of());
    }
}
