package com.planogram.planogrambackend.planogram.repository;

import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanogramProductRepository
        extends JpaRepository<PlanogramProduct, String> {

    List<PlanogramProduct> findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc(
            String planogramId);

    Optional<PlanogramProduct> findByPlanogramProductIdAndPlanogramPlanogramId(
            String planogramProductId,
            String planogramId
    );

    void deleteAllByPlanogramPlanogramId(String planogramId);

    boolean existsByProductProductId(String productId);
}
