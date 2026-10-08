package com.planogram.planogrambackend.inspection.document.embedded;

import lombok.Data;
import java.util.List;

/** Persisted worker comparison snapshot, separate from recognition confidence. */
@Data
public class ComplianceResult {
    private String modelVersion;
    private String scoreScope;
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
    private List<ProductResult> products;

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
}
