package com.planogram.planogrambackend.planogram.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanogramRepository
        extends BaseJpaRepository<Planogram, String>, JpaSpecificationExecutor<Planogram> {

    List<Planogram> findAllByStoreOrgId(String orgId);

    List<Planogram> findAllByStoreStoreIdIn(List<String> storeIds);

    Optional<Planogram> findByPlanogramIdAndStoreOrgId(
            String planogramId,
            String orgId
    );

    boolean existsByStoreStoreIdAndCode(
            String storeId,
            String code
    );

    boolean existsByStoreStoreIdAndCodeAndPlanogramIdNot(
            String storeId,
            String code,
            String planogramId
    );
}
