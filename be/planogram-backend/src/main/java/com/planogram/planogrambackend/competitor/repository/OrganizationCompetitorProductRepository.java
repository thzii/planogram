package com.planogram.planogrambackend.competitor.repository;

import com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProduct;
import com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProductId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationCompetitorProductRepository
        extends JpaRepository<
        OrganizationCompetitorProduct,
        OrganizationCompetitorProductId
        > {

    List<OrganizationCompetitorProduct>
    findAllByIdOrgIdAndIsActiveTrue(
            String orgId
    );

    Optional<OrganizationCompetitorProduct>
    findByIdOrgIdAndIdCompetitorProductId(
            String orgId,
            String competitorProductId
    );

    boolean existsByIdOrgIdAndIdCompetitorProductIdAndIsActiveTrue(
            String orgId,
            String competitorProductId
    );
}