package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryPageResponse;

import java.time.Instant;

public interface InspectionService {
    AnalysisSession getSessionById(String sessionId);
    InspectionHistoryPageResponse getHistory(int page, int size, String storeId, String planogramId,
                                             String status, Instant createdFrom, Instant createdTo);
    AnalysisSession createAnalysisSession(AnalyzeRequest request);
    void updateSessionWithAiResult(AiResultRequest request);
}
