package com.planogram.planogrambackend.product.entity;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.subcategory.entity.SubCategory;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "PRODUCT",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "UQ_Product_Org_SKU",
                        columnNames = {"OrgID", "SKU_Code"}
                ),
                @UniqueConstraint(
                        name = "UQ_Product_Org_ItemCode",
                        columnNames = {"OrgID", "Item_Code"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Product extends BaseEntity {

    @Id
    @Column(name = "ProductID", length = 36)
    private String productId;

    @Column(name = "SKU_Code", nullable = false, length = 100)
    private String skuCode;

    @Column(name = "Item_Code", nullable = false, length = 100)
    private String itemCode;

    @Column(name = "ProductName", nullable = false, length = 255)
    private String productName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "BrandID",
            nullable = false
    )
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "CategoryID",
            nullable = false
    )
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "SubCategoryID"
    )
    private SubCategory subCategory;

    @Column(
            name = "ReferenceImageUrl",
            columnDefinition = "TEXT"
    )
    private String referenceImageUrl;

    // Only the service changes this collection after validating explicit input.
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, referenceImageId ASC")
    private List<ProductReferenceImage> referenceImages = new ArrayList<>();

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;
}
