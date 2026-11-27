package com.planogram.planogrambackend.planogram.dto.response;

import com.planogram.planogrambackend.planogram.dto.response.CompetitorReferenceResponse;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class PlanogramResponse {

    private String planogramId;

    private String storeId;

    private String brandId;

    private String code;

    private String name;

    private String description;

    private String zoneCode;

    private String zoneName;

    private LocalDate validFrom;

    private LocalDate validTo;

    private String status;

    private String createdBy;

    private LocalDateTime createdAt;

    private String updatedBy;

    private LocalDateTime updatedAt;

    private PlanogramLayoutResponse layout;

    private List<PlanogramProductResponse> products;

    private List<CompetitorReferenceResponse> competitorProducts;

    private com.planogram.planogrambackend.planogram.document.CompliancePolicy compliancePolicy;

    private Map<String, Object> kpiRules;

    private Map<String, Object> targetMetrics;
}
