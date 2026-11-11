package com.planogram.planogrambackend.organization.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import com.planogram.planogrambackend.organization.entity.OrganizationRegistration;
import com.planogram.planogrambackend.organization.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface OrganizationRegistrationRepository extends BaseJpaRepository<OrganizationRegistration, String>, JpaSpecificationExecutor<OrganizationRegistration> {
    List<OrganizationRegistration> findAllByOrderByCreatedAtDesc();
    boolean existsByContactEmailIgnoreCaseAndStatus(String email, RegistrationStatus status);
}
