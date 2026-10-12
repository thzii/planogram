package com.planogram.planogrambackend.organization.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Dead legacy compatibility model; intentionally excluded from JPA. */
@Deprecated(forRemoval = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationUsage {
    private String usageId;
    private String orgId;
    private String billingMonth;
    private Integer totalSessionsProcessed;
    private Integer totalApiCalls;
}
