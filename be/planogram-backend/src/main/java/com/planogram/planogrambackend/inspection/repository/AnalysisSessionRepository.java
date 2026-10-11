package com.planogram.planogrambackend.inspection.repository;

import com.planogram.planogrambackend.common.repository.BaseMongoRepository;import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AnalysisSessionRepository extends BaseMongoRepository<AnalysisSession, String>, AnalysisSessionHistoryRepository {
    Optional<AnalysisSession> findBySessionId(String sessionId);
    Optional<AnalysisSession> findBySessionIdAndContextOrgId(String sessionId, String orgId);


}



