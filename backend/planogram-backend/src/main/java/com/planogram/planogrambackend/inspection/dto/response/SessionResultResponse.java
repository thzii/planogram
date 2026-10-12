package com.planogram.planogrambackend.inspection.dto.response;

import com.planogram.planogrambackend.inspection.document.embedded.DetectedObject;
import com.planogram.planogrambackend.inspection.document.embedded.SessionKpiResult;
import com.planogram.planogrambackend.inspection.document.embedded.ComplianceResult;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import java.time.Instant;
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
    private Double recognitionScore;
    private ComplianceResult complianceResult;
    private String failureReason;
    private SessionContext context;
    private MediaAsset mediaAsset;
    private InspectionSnapshot inspectionSnapshot;
    private Instant createdAt;
    private Instant completedAt;
    private String complianceGrade;
    private List<DetectedObject> detectedObjects;
    private List<SessionKpiResult> sessionKpiResults;
}
