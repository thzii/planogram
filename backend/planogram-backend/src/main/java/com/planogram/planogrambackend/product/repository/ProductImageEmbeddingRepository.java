package com.planogram.planogrambackend.product.repository;

import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductImageEmbeddingRepository extends BaseJpaRepository<ProductImageEmbedding, String> {

    List<ProductImageEmbedding> findAllByProductImageProductImageIdOrderByCreatedAtAsc(String productImageId);

    List<ProductImageEmbedding> findAllByModelNameAndModelVersionAndStatus(
            String modelName, String modelVersion, ProductImageEmbeddingStatus status);

    boolean existsByProductImageProductImageIdAndModelNameAndModelVersionAndEmbeddingTypeAndPreprocessingVersion(
            String productImageId,
            String modelName,
            String modelVersion,
            String embeddingType,
            String preprocessingVersion);

    Optional<ProductImageEmbedding> findByProductImageProductImageIdAndModelNameAndModelVersionAndEmbeddingTypeAndPreprocessingVersion(
            String productImageId,
            String modelName,
            String modelVersion,
            String embeddingType,
            String preprocessingVersion);

    Optional<ProductImageEmbedding> findByEmbeddingIdAndProductImageProductOrgId(
            String embeddingId, String orgId);

    @Query("""
            select embedding from ProductImageEmbedding embedding
            join fetch embedding.productImage image
            join fetch image.product product
            where product.orgId = :orgId
              and product.isActive = true
              and image.status = com.planogram.planogrambackend.product.enums.ProductImageStatus.ACTIVE
              and embedding.status = com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus.READY
              and embedding.modelName = :modelName
              and embedding.modelVersion = :modelVersion
              and embedding.embeddingType = :embeddingType
              and embedding.preprocessingVersion = :preprocessingVersion
              and embedding.vectorDimension = :vectorDimension
            order by product.productId, image.productImageId
            """)
    List<ProductImageEmbedding> findRecognitionCandidates(
            @Param("orgId") String orgId,
            @Param("modelName") String modelName,
            @Param("modelVersion") String modelVersion,
            @Param("embeddingType") String embeddingType,
            @Param("preprocessingVersion") String preprocessingVersion,
            @Param("vectorDimension") Integer vectorDimension);
}
