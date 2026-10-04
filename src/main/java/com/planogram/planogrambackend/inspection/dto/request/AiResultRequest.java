package com.planogram.planogrambackend.inspection.dto.request;

import com.planogram.planogrambackend.inspection.document.embedded.*;
import lombok.Data;

import java.util.List;

@Data
public class AiResultRequest {
    private String sessionId;
    private String aiModelVersion;
    private Long processingTimeMs;
    private MediaAsset mediaAsset;
    private Double totalComplianceScore;
    private String complianceGrade;
    private List<DetectedObject> detectedObjects;
    private List<SessionKpiResult> sessionKpiResults;
    private List<MetricLog> metricLogs;
    private List<BrandSummary> brandSummaryReports;
}