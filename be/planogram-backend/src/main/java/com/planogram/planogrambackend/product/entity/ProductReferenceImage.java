package com.planogram.planogrambackend.product.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "product_reference_image", uniqueConstraints = @UniqueConstraint(
        name = "UQ_ProductReferenceImage_Product_URL", columnNames = {"ProductID", "ImageURL"}))
@Getter
@Setter
@NoArgsConstructor
public class ProductReferenceImage extends BaseEntity {
    @Id
    @Column(name = "ReferenceImageID", length = 36, nullable = false)
    private String referenceImageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "ImageURL", nullable = false, length = 1000)
    private String imageUrl;
}
