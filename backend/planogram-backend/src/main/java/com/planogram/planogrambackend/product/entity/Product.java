package com.planogram.planogrambackend.product.entity;

import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.common.entity.OrganizationOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "product", uniqueConstraints = @UniqueConstraint(
        name = "uq_product_org_sku", columnNames = {"OrgID", "SKU_Code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Product extends OrganizationOwnedEntity {

    @Id
    @Column(name = "ProductID", nullable = false, length = 64)
    private String productId;

    @Column(name = "SKU_Code", nullable = false, length = 150)
    private String skuCode;

    @Column(name = "ProductName", nullable = false, length = 255)
    private String productName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "BrandID")
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CategoryID")
    private Category category;

    @Column(name = "Barcode", length = 100)
    private String barcode;

    @Column(name = "Description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "ThumbnailURL", length = 2048)
    private String thumbnailUrl;

    @Column(name = "ThumbnailObjectKey", length = 1024)
    private String thumbnailObjectKey;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;

    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC")
    private List<ProductImage> images = new ArrayList<>();
}
