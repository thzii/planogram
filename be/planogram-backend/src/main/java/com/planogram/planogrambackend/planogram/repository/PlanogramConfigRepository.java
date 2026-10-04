package com.planogram.planogrambackend.planogram.repository;

import com.planogram.planogrambackend.common.repository.BaseMongoRepository;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlanogramConfigRepository
        extends BaseMongoRepository<PlanogramConfig, String> {

    Optional<PlanogramConfig> findByPlanogramIdAndOrgId(
            String planogramId,
            String orgId
    );
}