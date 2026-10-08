package com.planogram.planogrambackend.brand.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "brand", uniqueConstraints = @UniqueConstraint(
        name = "uq_brand_name", columnNames = "BrandName"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Brand extends BaseEntity {

    @Id
    @Column(name = "BrandID", nullable = false, length = 64)
    private String brandId;

    @Column(name = "BrandName", nullable = false, length = 255)
    private String brandName;

    @Lob
    @Column(name = "Description")
    private String description;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;
}
