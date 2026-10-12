package com.planogram.planogrambackend.planogram.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.store.entity.Store;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "planogram", uniqueConstraints = @UniqueConstraint(
        name = "uq_planogram_store_code", columnNames = {"StoreID", "Code"}))
@Getter
@Setter
@NoArgsConstructor
public class Planogram extends BaseEntity {

    @Id
    @Column(name = "PlanogramID", length = 64, nullable = false)
    private String planogramId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "StoreID", nullable = false)
    private Store store;

    @Column(name = "Code", nullable = false, length = 100)
    private String code;

    @Column(name = "Name", nullable = false, length = 255)
    private String name;

    @Column(name = "Description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "ZoneCode", length = 100)
    private String zoneCode;

    @Column(name = "ZoneName", length = 150)
    private String zoneName;

    @Column(name = "ValidFrom", nullable = false)
    private LocalDate validFrom;

    @Column(name = "ValidTo")
    private LocalDate validTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false, length = 20)
    private PlanogramStatus status = PlanogramStatus.DRAFT;

    @Column(name = "CreatedBy", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;

    /** Compatibility accessor; Store remains the only persisted ownership relation. */
    public String getStoreId() {
        return store != null ? store.getStoreId() : null;
    }

    public void setStoreId(String storeId) {
        if (storeId == null) {
            store = null;
            return;
        }
        Store reference = new Store();
        reference.setStoreId(storeId);
        store = reference;
    }
}
