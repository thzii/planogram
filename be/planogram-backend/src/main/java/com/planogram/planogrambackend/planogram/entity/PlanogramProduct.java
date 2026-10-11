package com.planogram.planogrambackend.planogram.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.product.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "planogram_product")
@Getter
@Setter
@NoArgsConstructor
public class PlanogramProduct extends BaseEntity {

    @Id
    @Column(name = "PlanogramProductID", length = 64, nullable = false)
    private String planogramProductId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PlanogramID", nullable = false)
    private Planogram planogram;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private Product product;

    @Column(name = "ExpectedQuantity", nullable = false)
    private Integer expectedQuantity = 1;

    @Column(name = "ExpectedRow")
    private Integer expectedRow;

    @Column(name = "ExpectedOrder")
    private Integer expectedOrder;

    @Column(name = "ExpectedPosition", length = 150)
    private String expectedPosition;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;

    public PlanogramProduct(String planogramProductId, String planogramId, String productId,
                            Integer expectedQuantity, Integer expectedRow, Integer expectedOrder,
                            String expectedPosition) {
        this.planogramProductId = planogramProductId;
        setPlanogramId(planogramId);
        setProductId(productId);
        this.expectedQuantity = expectedQuantity;
        this.expectedRow = expectedRow;
        this.expectedOrder = expectedOrder;
        this.expectedPosition = expectedPosition;
    }

    public String getPlanogramId() {
        return planogram != null ? planogram.getPlanogramId() : null;
    }

    public void setPlanogramId(String planogramId) {
        if (planogramId == null) {
            planogram = null;
            return;
        }
        Planogram reference = new Planogram();
        reference.setPlanogramId(planogramId);
        planogram = reference;
    }

    public String getProductId() {
        return product != null ? product.getProductId() : null;
    }

    public void setProductId(String productId) {
        if (productId == null) {
            product = null;
            return;
        }
        Product reference = new Product();
        reference.setProductId(productId);
        product = reference;
    }
}
