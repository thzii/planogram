package com.planogram.planogrambackend.planogram.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "planogram_product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PlanogramProduct {

    @Id
    @Column(name = "PlanogramProductID", length = 36, nullable = false)
    private String planogramProductId;

    @Column(name = "PlanogramID", length = 36, nullable = false)
    private String planogramId;

    @Column(name = "ProductID", length = 36, nullable = false)
    private String productId;

    @Column(name = "ExpectedQuantity")
    private Integer expectedQuantity;

    @Column(name = "ExpectedRow")
    private Integer expectedRow;

    @Column(name = "ExpectedOrder")
    private Integer expectedOrder;

    @Column(name = "ExpectedPosition", length = 100)
    private String expectedPosition;
}