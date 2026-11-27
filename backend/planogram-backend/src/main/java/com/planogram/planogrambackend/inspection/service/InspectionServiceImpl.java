package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryPageResponse;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import java.time.Instant;

@Service
public class InspectionServiceImpl implements InspectionService {
    private final InspectionQueries queries;
    private final InspectionCreator creator;
    private final InspectionResultWriter resultWriter;

    public InspectionServiceImpl(AnalysisSessionRepository sessionRepository, InspectionProducer inspectionProducer, PlanogramService planogramService, PlanogramRepository planogramRepository, StoreRepository storeRepository, StoreAccessService storeAccessService) {
        InspectionAccess access = new InspectionAccess(sessionRepository, planogramService, storeRepository);
        InspectionSnapshotFactory snapshots = new InspectionSnapshotFactory();
        this.queries = new InspectionQueries(sessionRepository, planogramRepository, storeRepository, storeAccessService, access);
        this.creator = new InspectionCreator(sessionRepository, inspectionProducer, planogramService, storeAccessService, access, snapshots);
        this.resultWriter = new InspectionResultWriter(sessionRepository, access);
    }

    @Override
    @Transactional(readOnly = true)
    public InspectionHistoryPageResponse getHistory(
            int page,
            int size,
            String storeId,
            String planogramId,
            String status,
            Instant createdFrom,
            Instant createdTo) {
        return queries.getHistory(page, size, storeId, planogramId, status, createdFrom, createdTo);
    }

    @Override
    @Transactional(readOnly = true)
    public AnalysisSession getSessionById(String sessionId) {
        return queries.getSessionById(sessionId);
    }

    @Override
    @Transactional
    public AnalysisSession createAnalysisSession(AnalyzeRequest request) {
        return creator.createAnalysisSession(request);
    }

    @Override
    @Transactional
    public void updateSessionWithAiResult(AiResultRequest request) {
        resultWriter.updateSessionWithAiResult(request);
    }
}
