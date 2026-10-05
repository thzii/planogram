package com.planogram.planogrambackend.product.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "PRODUCT_REFERENCE_IMAGE",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "UQ_ProductReferenceImage_Product_URL",
                        columnNames = {"ProductID", "ImageURL"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductReferenceImage extends BaseEntity {

    @Id
    @Column(name = "ReferenceImageID", length = 36, nullable = false)
    private String referenceImageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "ImageURL", nullable = false, length = 700)
    private String imageUrl;
}
