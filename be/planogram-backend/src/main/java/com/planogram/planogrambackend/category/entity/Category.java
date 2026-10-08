package com.planogram.planogrambackend.category.entity;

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
@Table(name = "category", uniqueConstraints = @UniqueConstraint(
        name = "uq_category_name", columnNames = "CategoryName"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Category extends BaseEntity {

    @Id
    @Column(name = "CategoryID", nullable = false, length = 64)
    private String categoryId;

    @Column(name = "CategoryName", nullable = false, length = 255)
    private String categoryName;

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
