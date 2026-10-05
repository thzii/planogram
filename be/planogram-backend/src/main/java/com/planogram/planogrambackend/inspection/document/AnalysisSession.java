package com.planogram.planogrambackend.inspection.document;

import com.planogram.planogrambackend.common.multitenancy.TenantAware;import com.planogram.planogrambackend.inspection.document.embedded.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.Date;
import java.util.List;

@Document(collection = "ANALYSIS_SESSION")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisSession implements TenantAware {

    @Id
    private String id;

    @Field("SessionID")
    private String sessionId;

    @Field("Status")
    private String status; // VD: "PENDING", "PROCESSING", "COMPLETED", "FAILED"

    @Field("ErrorMessage")
    private String errorMessage;

    @Field("AiModelVersion")
    private String aiModelVersion;

    @Field("TotalComplianceScore")
    private Double totalComplianceScore;

    @Field("ComplianceGrade")
    private String complianceGrade;

    @Field("TotalExpected")
    private Integer totalExpected;

    @Field("TotalDetected")
    private Integer totalDetected;

    @Field("CorrectCount")
    private Integer correctCount;

    @Field("MissingCount")
    private Integer missingCount;

    @Field("MisplacedCount")
    private Integer misplacedCount;

    @Field("UnknownCount")
    private Integer unknownCount;

    @Field("ProcessingTimeMs")
    private Long processingTimeMs;

    @Field("CreatedAt")
    private Instant createdAt;

    @Field("CompletedAt")
    private Instant completedAt;

    @Field("Zone_X1")
    private Integer zoneX1;

    @Field("Zone_Y1")
    private Integer zoneY1;

    @Field("Zone_X2")
    private Integer zoneX2;

    @Field("Zone_Y2")
    private Integer zoneY2;

    @Field("Context")
    private SessionContext context;

    @Field("MediaAsset")
    private MediaAsset mediaAsset;

    @Field("DetectedObject")
    private List<DetectedObject> detectedObjects;

    @Field("PlanogramComparisonResult")
    private List<PlanogramComparisonResult> comparisonResults;

    @Field("SessionKpiResult")
    private List<SessionKpiResult> sessionKpiResults;

    @Field("MetricLog")
    private List<MetricLog> metricLogs;

    @Field("BrandSummaryReport")
    private List<BrandSummary> brandSummaryReports;

    @Override
    public String getOrgId() {
        return context != null ? context.getOrgId() : null;
    }

    @Override
    public void setOrgId(String orgId) {
        if (context == null) context = new SessionContext();
        context.setOrgId(orgId);
    }
}


