package com.planogram.planogrambackend.planogram.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanogramRepository
        extends BaseJpaRepository<Planogram, String> {

    List<Planogram> findAllByOrgId(String orgId);

    Optional<Planogram> findByPlanogramIdAndOrgId(
            String planogramId,
            String orgId
    );

    boolean existsByCodeAndOrgId(
            String code,
            String orgId
    );

    boolean existsByCodeAndOrgIdAndPlanogramIdNot(
            String code,
            String orgId,
            String planogramId
    );
}