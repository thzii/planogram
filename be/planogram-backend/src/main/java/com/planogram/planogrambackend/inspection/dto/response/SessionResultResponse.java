package com.planogram.planogrambackend.inspection.dto.response;

import com.planogram.planogrambackend.inspection.document.embedded.DetectedObject;
import com.planogram.planogrambackend.inspection.document.embedded.PlanogramComparisonResult;
import com.planogram.planogrambackend.inspection.document.embedded.SessionKpiResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionResultResponse {
    private String sessionId;
    private String status;
    private String errorMessage;
    private String planogramId;
    private String originalImageUrl;
    private String resultImageUrl;
    private Instant createdAt;
    private Double totalComplianceScore;
    private String complianceGrade;
    private Integer totalExpected;
    private Integer totalDetected;
    private Integer correctCount;
    private Integer missingCount;
    private Integer misplacedCount;
    private Integer unknownCount;
    private List<DetectedObject> detectedObjects;
    private List<PlanogramComparisonResult> comparisonResults;
    private List<SessionKpiResult> sessionKpiResults;
}
