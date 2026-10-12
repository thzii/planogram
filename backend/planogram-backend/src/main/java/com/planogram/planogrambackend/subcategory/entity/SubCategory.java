package com.planogram.planogrambackend.subcategory.entity;

import com.planogram.planogrambackend.category.entity.Category;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Legacy API compatibility model; intentionally not a JPA entity. */
@Deprecated(forRemoval = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubCategory {
    private String subCategoryId;
    private Category category;
    private String subCategoryName;
    private Boolean isActive = true;
}
