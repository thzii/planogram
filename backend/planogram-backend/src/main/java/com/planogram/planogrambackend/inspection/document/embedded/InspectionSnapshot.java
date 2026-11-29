package com.planogram.planogrambackend.inspection.document.embedded;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Immutable-by-lifecycle business input captured before an inspection is queued. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InspectionSnapshot {
    private String snapshotVersion;
    private CaptureEvidence captureEvidence;
    private ShelfGeometry shelfGeometry;

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class CaptureEvidence {
        private Boolean fullShelfConfirmed;
        private Boolean emptyShelfConfirmed;
        private String source;
        private String confirmedBy;
        private Instant confirmedAt;
    }

    private Instant capturedAt;
    private String storeId;
    private String storeCode;
    private String storeName;
    private String planogramId;
    private String planogramCode;
    private String planogramName;
    private String planogramDescription;
    private String zoneCode;
    private String zoneName;
    private LocalDate validFrom;
    private LocalDate validTo;
    private String planogramStatus;
    private LayoutSnapshot layout;
    private List<ProductBlockSnapshot> products;
    private List<String> competitorProductIds;
    private com.planogram.planogrambackend.planogram.document.CompliancePolicy compliancePolicy;

    private Map<String, Object> kpiRules;
    private Map<String, Object> targetMetrics;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LayoutSnapshot {
        private Integer rows;
        private Integer columns;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductBlockSnapshot {
        private String planogramProductId;
        private String productId;
        private String skuCode;
        private String productName;
        private Integer expectedQuantity;
        private Integer expectedRow;
        private Integer expectedOrder;
        private String expectedPosition;
    }
}
