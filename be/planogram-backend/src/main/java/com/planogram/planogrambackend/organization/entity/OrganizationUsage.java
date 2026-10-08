package com.planogram.planogrambackend.organization.entity;

import com.planogram.planogrambackend.common.entity.OrganizationOwnedEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ORGANIZATION_USAGE")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationUsage extends OrganizationOwnedEntity {

    @Id
    @Column(name = "UsageID", length = 36)
    private String usageId;

    @Column(name = "BillingMonth", nullable = false, length = 7)
    private String billingMonth;

    @Column(name = "TotalSessionsProcessed", nullable = false)
    private Integer totalSessionsProcessed;

    @Column(name = "TotalApiCalls", nullable = false)
    private Integer totalApiCalls;
}


