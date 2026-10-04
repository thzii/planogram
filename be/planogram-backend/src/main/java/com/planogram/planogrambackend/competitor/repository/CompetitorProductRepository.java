package com.planogram.planogrambackend.competitor.repository;

import com.planogram.planogrambackend.competitor.entity.CompetitorProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompetitorProductRepository
        extends JpaRepository<CompetitorProduct, String> {

    List<CompetitorProduct>
    findAllByIsActiveTrueOrderByBrandNameAscProductNameAsc();

    Optional<CompetitorProduct>
    findByCompetitorProductId(
            String competitorProductId
    );

    Optional<CompetitorProduct>
    findBySkuCode(
            String skuCode
    );

    boolean existsBySkuCode(
            String skuCode
    );

    boolean existsBySkuCodeAndCompetitorProductIdNot(
            String skuCode,
            String competitorProductId
    );
}