package com.planogram.planogrambackend.subcategory.entity;

import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.common.entity.OrganizationOwnedEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "SUBCATEGORY",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "UQ_SubCategory_Category_Name",
                        columnNames = {"CategoryID", "SubCategoryName"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubCategory extends OrganizationOwnedEntity {

    @Id
    @Column(name = "SubCategoryID", length = 36)
    private String subCategoryId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "CategoryID",
            nullable = false
    )
    private Category category;

    @Column(
            name = "SubCategoryName",
            nullable = false,
            length = 100
    )
    private String subCategoryName;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;
}
