package com.planogram.planogrambackend.subcategory.repository;

import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubCategoryRepository
        extends JpaRepository<SubCategory, String> {

    List<SubCategory> findAllByCategory_CategoryIdAndOrgId(
            String categoryId,
            String orgId
    );

    Optional<SubCategory> findBySubCategoryIdAndOrgId(
            String subCategoryId,
            String orgId
    );

    boolean existsByCategory_CategoryIdAndSubCategoryNameAndOrgId(
            String categoryId,
            String subCategoryName,
            String orgId
    );
}