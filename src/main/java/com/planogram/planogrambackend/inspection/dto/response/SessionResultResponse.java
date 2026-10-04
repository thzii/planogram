package com.planogram.planogrambackend.inspection.dto.response;

import com.planogram.planogrambackend.inspection.document.embedded.DetectedObject;
import com.planogram.planogrambackend.inspection.document.embedded.SessionKpiResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionResultResponse {
    private String sessionId;
    private String status;
    private Double totalComplianceScore;
    private String complianceGrade;
    private List<DetectedObject> detectedObjects;
    private List<SessionKpiResult> sessionKpiResults;
}