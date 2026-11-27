package com.planogram.planogrambackend.planogram.document;

import com.planogram.planogrambackend.common.multitenancy.TenantAware;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.List;
import java.util.Map;

@Document(collection = "PLANOGRAM_CONFIG")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PlanogramConfig implements TenantAware {

    @Id
    private String id;

    @Field("OrgID")
    private String orgId;

    @Field("PlanogramID")
    private String planogramId;

    @Field("Layout")
    private PlanogramLayout layout;

    @Field("CompetitorProducts")
    private List<String> competitorProducts;

    @Field("KPIRules")
    private com.planogram.planogrambackend.planogram.document.CompliancePolicy compliancePolicy;

    private Map<String, Object> kpiRules;

    @Field("TargetMetrics")
    private Map<String, Object> targetMetrics;
}