package com.planogram.planogrambackend.store.entity;

import com.planogram.planogrambackend.common.entity.OrganizationOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "store", uniqueConstraints = @UniqueConstraint(
        name = "uq_store_org_code", columnNames = {"OrgID", "StoreCode"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Store extends OrganizationOwnedEntity {

    @Id
    @Column(name = "StoreID", nullable = false, length = 64)
    private String storeId;

    @Column(name = "StoreCode", length = 100)
    private String storeCode;

    @Column(name = "StoreName", nullable = false, length = 255)
    private String storeName;

    @Column(name = "Address", length = 500)
    private String address;

    @Column(name = "Region", length = 150)
    private String region;

    @Column(name = "GPS_Lat", precision = 10, scale = 7)
    private BigDecimal gpsLat;

    @Column(name = "GPS_Long", precision = 10, scale = 7)
    private BigDecimal gpsLong;

    @Column(name = "OwnerName", length = 150)
    private String ownerName;

    @Column(name = "OwnerPhone", length = 30)
    private String ownerPhone;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;
}
