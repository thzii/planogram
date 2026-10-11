package com.planogram.planogrambackend.product.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductImageRepository extends BaseJpaRepository<ProductImage, String> {

    List<ProductImage> findAllByProductProductIdAndProductOrgIdOrderByCreatedAtAsc(
            String productId, String orgId);

    List<ProductImage> findAllByProductProductIdAndProductOrgIdAndStatusOrderByCreatedAtAsc(
            String productId, String orgId, ProductImageStatus status);

    Optional<ProductImage> findByProductImageIdAndProductProductIdAndProductOrgId(
            String productImageId, String productId, String orgId);
}
