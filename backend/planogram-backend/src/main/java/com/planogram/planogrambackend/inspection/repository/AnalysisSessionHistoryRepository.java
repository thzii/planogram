package com.planogram.planogrambackend.inspection.repository;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.Collection;

public interface AnalysisSessionHistoryRepository {
    Page<AnalysisSession> findHistory(
            String orgId,
            Collection<String> accessibleStoreIds,
            String storeId,
            String planogramId,
            String status,
            Instant createdFrom,
            Instant createdTo,
            int page,
            int size);
}
