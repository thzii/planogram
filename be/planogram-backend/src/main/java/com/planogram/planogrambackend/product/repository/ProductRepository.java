package com.planogram.planogrambackend.product.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import com.planogram.planogrambackend.product.entity.Product;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends BaseJpaRepository<Product, String> {

    List<Product> findAllByOrgId(String orgId);

    Optional<Product> findByProductIdAndOrgId(
            String productId,
            String orgId
    );

    boolean existsBySkuCodeAndOrgId(
            String skuCode,
            String orgId
    );

    boolean existsByItemCodeAndOrgId(
            String itemCode,
            String orgId
    );

    boolean existsBySkuCodeAndOrgIdAndProductIdNot(
            String skuCode,
            String orgId,
            String productId
    );

    boolean existsByItemCodeAndOrgIdAndProductIdNot(
            String itemCode,
            String orgId,
            String productId
    );
}