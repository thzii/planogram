package com.planogram.planogrambackend.organization.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;import com.planogram.planogrambackend.organization.entity.OrganizationUsage;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrganizationUsageRepository extends BaseJpaRepository<OrganizationUsage, String> {
    Optional<OrganizationUsage> findByOrgIdAndBillingMonth(String orgId, String billingMonth);
}



