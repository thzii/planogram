package com.planogram.planogrambackend.common.multitenancy;

public interface TenantAware {
    void setOrgId(String orgId);
    String getOrgId();
}

