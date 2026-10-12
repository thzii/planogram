package com.planogram.planogrambackend.product.entity;

import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "product_image_embedding", uniqueConstraints = @UniqueConstraint(
        name = "uq_image_model_embedding",
        columnNames = {"ProductImageID", "ModelName", "ModelVersion", "EmbeddingType", "PreprocessingVersion"}))
@Getter
@Setter
@NoArgsConstructor
public class ProductImageEmbedding {

    @Id
    @Column(name = "EmbeddingID", nullable = false, length = 64)
    private String embeddingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductImageID", nullable = false)
    private ProductImage productImage;

    @Column(name = "ModelName", nullable = false, length = 150)
    private String modelName;

    @Column(name = "ModelVersion", nullable = false, length = 100)
    private String modelVersion;

    @Column(name = "EmbeddingType", nullable = false, length = 100)
    private String embeddingType = "IMAGE_FEATURE";

    @Column(name = "VectorDimension", nullable = false)
    private Integer vectorDimension;

    @Column(name = "EmbeddingData", columnDefinition = "LONGTEXT")
    private String embeddingData;

    @Column(name = "VectorRef", length = 1024)
    private String vectorRef;

    @Column(name = "PreprocessingVersion", nullable = false, length = 100)
    private String preprocessingVersion = "v1";

    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false, length = 20)
    private ProductImageEmbeddingStatus status = ProductImageEmbeddingStatus.PROCESSING;

    @Column(name = "CreatedAt", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @PrePersist
    void initializeCreatedAt() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
