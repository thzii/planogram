package com.planogram.planogrambackend.category.repository;

import com.planogram.planogrambackend.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, String> {

    List<Category> findAllByOrgId(String orgId);

    Optional<Category> findByCategoryIdAndOrgId(
            String categoryId,
            String orgId
    );

    boolean existsByCategoryNameAndOrgId(
            String categoryName,
            String orgId
    );
}