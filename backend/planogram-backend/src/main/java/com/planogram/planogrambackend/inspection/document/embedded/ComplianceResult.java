package com.planogram.planogrambackend.inspection.document.embedded;

import lombok.Data;
import java.util.List;

/** Persisted worker comparison snapshot, separate from recognition confidence. */
@Data
public class ComplianceResult {
    private String modelVersion;
    private String decision;
    private Boolean reviewRequired;
    private String captureCoverage;
    private com.planogram.planogrambackend.planogram.document.CompliancePolicy compliancePolicy;
    private InspectionSnapshot.CaptureEvidence captureEvidence;
    private Double blockEvaluationCoverage;
    private Integer unauthorizedFacings;
    private Integer extraBlockFacings;
    private List<AuditRuleResult> ruleResults;
    private java.util.Map<String, AuditMetric> metricResults;

    @Data
    public static class AuditRuleResult {
        private String ruleId;
        private String ruleType;
        private String status;
        private Boolean required;
        private String severity;
        private String reason;
        private Integer expectedValue;
        private Integer observedValue;
        private String expectedBlockId;
        private List<String> objectIds;
    }

    @Data
    public static class AuditMetric {
        private String status;
        private Double score;
        private Integer passed;
        private Integer evaluated;
        private Integer total;
    }

    private String comparatorVersion;
    private String scoreScope;
    private String blockComplianceStatus;
    private Double blockComplianceScore;
    private Double planogramComplianceScore;
    private String planogramComplianceStatus;
    private Integer expectedFacings;
    private Integer correctFacings;
    private Double evaluationCoverage;
    private Double presenceScore;
    private Integer totalExpectedBlocks;
    private Integer totalObservedBlocks;
    private Integer totalEvaluatableExpectedBlocks;
    private Integer correctBlocks;
    private Integer missingBlocks;
    private Integer misplacedBlocks;
    private Integer extraBlocks;
    private Integer unknownObjects;
    private Integer ambiguousBlocks;
    private Integer unevaluableBlocks;
    private Double quantityScore;
    private Integer expectedUnits;
    private Integer matchedUnits;
    private Integer missingUnits;
    private Integer extraUnits;
    private Integer unknownCount;
    private Integer missingProductCount;
    private Integer misplacedCount;
    private String rowInferenceMethod;
    private String orderInferenceMethod;
    private List<String> limitations;
    private List<String> evaluationLimitations;
    private List<ProductResult> products;
    private List<ExpectedBlockResult> expectedBlocks;
    private List<ObservedBlockResult> observedBlocks;
    private List<MatchedBlockResult> matchedBlocks;

    @Data
    public static class ProductResult {
        private String productId;
        private String productName;
        private Integer expectedQuantity;
        private Integer actualQuantity;
        private Integer expectedRow;
        private Integer expectedOrder;
        private String expectedPosition;
        private List<Integer> observedRows;
        private List<Integer> observedOrders;
        private Integer missingQuantity;
        private Integer extraQuantity;
        private String status;
        private String placementStatus;
    }

    @Data
    public static class ExpectedBlockResult {
        private String expectedBlockId;
        private String planogramProductId;
        private String productId;
        private String productName;
        private Integer expectedRow;
        private Integer expectedOrder;
        private Integer expectedQuantity;
        private String expectedPosition;
        private String status;
        private String matchedObservedBlockId;
        private String reason;
        private Boolean evaluable;
    }

    @Data
    public static class ObservedBlockResult {
        private String observedBlockId;
        private String productId;
        private Integer observedRow;
        private Integer inferredGroupIndex;
        private Integer observedOrder;
        private Integer actualQuantity;
        private List<String> objectIds;
        private List<BoundingBoxSnapshot> boundingBoxes;
        private String status;
        private String matchedExpectedBlockId;
        private String reason;
    }

    @Data
    public static class BoundingBoxSnapshot {
        private Double x;
        private Double y;
        private Double w;
        private Double h;
    }

    @Data
    public static class MatchedBlockResult {
        private String expectedBlockId;
        private String observedBlockId;
        private String productId;
        private Integer expectedRow;
        private Integer expectedOrder;
        private Integer observedRow;
        private Integer observedOrder;
        private String status;
        private String reason;
    }
}
