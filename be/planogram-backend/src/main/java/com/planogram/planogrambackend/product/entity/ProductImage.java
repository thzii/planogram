package com.planogram.planogrambackend.product.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "product_image")
@Getter
@Setter
@NoArgsConstructor
public class ProductImage extends BaseEntity {

    @Id
    @Column(name = "ProductImageID", nullable = false, length = 64)
    private String productImageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "ImageURL", nullable = false, length = 2048)
    private String imageUrl;

    @Column(name = "ObjectKey", nullable = false, length = 1024)
    private String objectKey;

    @Column(name = "OriginalFileName", length = 255)
    private String originalFileName;

    @Column(name = "MimeType", length = 100)
    private String mimeType;

    @Column(name = "FileSizeBytes")
    private Long fileSizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false, length = 20)
    private ProductImageStatus status = ProductImageStatus.ACTIVE;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;

    @OneToMany(mappedBy = "productImage", fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC")
    private List<ProductImageEmbedding> embeddings = new ArrayList<>();
}
