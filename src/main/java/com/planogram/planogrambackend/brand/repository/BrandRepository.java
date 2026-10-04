package com.planogram.planogrambackend.brand.repository;

import com.planogram.planogrambackend.brand.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BrandRepository extends JpaRepository<Brand, String> {

    List<Brand> findAllByOrgId(String orgId);

    Optional<Brand> findByBrandIdAndOrgId(
            String brandId,
            String orgId
    );

    boolean existsByBrandNameAndOrgId(
            String brandName,
            String orgId
    );
}