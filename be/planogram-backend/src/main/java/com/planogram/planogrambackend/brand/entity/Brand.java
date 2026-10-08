package com.planogram.planogrambackend.brand.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "BRAND",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "UQ_Brand_Org_Name",
                        columnNames = {"OrgID", "BrandName"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Brand extends BaseEntity {

    @Id
    @Column(name = "BrandID", length = 36)
    private String brandId;

    @Column(name = "BrandName", nullable = false, length = 100)
    private String brandName;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;
}