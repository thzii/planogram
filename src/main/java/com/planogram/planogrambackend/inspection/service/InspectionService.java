package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;

public interface InspectionService {
    AnalysisSession getSessionById(String sessionId);
    AnalysisSession createAnalysisSession(AnalyzeRequest request);
    void updateSessionWithAiResult(AiResultRequest request);
}