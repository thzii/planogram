package com.planogram.planogrambackend.inspection.dto.response;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

@Value
@Builder
public class InspectionHistoryItemResponse {
    String sessionId;
    Instant createdAt;
    Instant completedAt;
    String storeId;
    String storeName;
    String planogramId;
    String planogramName;
    String zoneCode;
    String zoneName;
    String status;
    String snapshotVersion;
    String complianceModelVersion;
    String comparatorVersion;
    Double blockComplianceScore;
    Double planogramComplianceScore;
    String decision;
    Boolean reviewRequired;
    Double quantityScore;
    String failureReason;
}
