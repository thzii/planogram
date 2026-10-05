package com.planogram.planogrambackend.inspection.dto.request;

import com.planogram.planogrambackend.inspection.document.embedded.*;
import lombok.Data;

import java.util.List;

@Data
public class AiResultRequest {
    private String sessionId;
    private String status;
    private String errorMessage;
    private String aiModelVersion;
    private Long processingTimeMs;
    private MediaAsset mediaAsset;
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
    private List<MetricLog> metricLogs;
    private List<BrandSummary> brandSummaryReports;
}
