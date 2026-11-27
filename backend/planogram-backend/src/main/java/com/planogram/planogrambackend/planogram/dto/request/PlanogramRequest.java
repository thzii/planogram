package com.planogram.planogrambackend.planogram.dto.request;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Data
public class PlanogramRequest {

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

    private PlanogramLayoutRequest layout;

    private List<PlanogramProductRequest> products;

    private List<String> competitorProducts;

    private com.planogram.planogrambackend.planogram.document.CompliancePolicy compliancePolicy;

    private Map<String, Object> kpiRules;

    private Map<String, Object> targetMetrics;
}
