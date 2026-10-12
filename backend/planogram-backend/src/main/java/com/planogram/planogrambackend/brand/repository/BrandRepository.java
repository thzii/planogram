package com.planogram.planogrambackend.brand.repository;

import com.planogram.planogrambackend.brand.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BrandRepository extends JpaRepository<Brand, String> {

    Optional<Brand> findByBrandId(String brandId);

    boolean existsByBrandName(String brandName);

    boolean existsByBrandNameAndBrandIdNot(String brandName, String brandId);
}
