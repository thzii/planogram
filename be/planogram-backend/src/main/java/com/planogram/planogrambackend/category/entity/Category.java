package com.planogram.planogrambackend.category.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "CATEGORY",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "UQ_Category_Org_Name",
                        columnNames = {"OrgID", "CategoryName"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Category extends BaseEntity {

    @Id
    @Column(name = "CategoryID", length = 36)
    private String categoryId;

    @Column(name = "CategoryName", nullable = false, length = 100)
    private String categoryName;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;
}