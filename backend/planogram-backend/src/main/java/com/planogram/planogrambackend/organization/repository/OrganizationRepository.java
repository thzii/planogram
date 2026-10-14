package com.planogram.planogrambackend.organization.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;import com.planogram.planogrambackend.organization.entity.Organization;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrganizationRepository extends BaseJpaRepository<Organization, String> {
    Optional<Organization> findByOrgName(String orgName);
    boolean existsByOrgNameIgnoreCase(String orgName);
}



