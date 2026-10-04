package com.planogram.planogrambackend.store.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "store")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Store {

    @Id
    @Column(name = "StoreID", length = 36)
    private String storeId;

    @Column(name = "StoreCode", nullable = false, unique = true, length = 100)
    private String storeCode;

    @Column(name = "StoreName", nullable = false, length = 255)
    private String storeName;

    @Column(name = "StoreType", length = 100)
    private String storeType;

    @Column(name = "Address", length = 500)
    private String address;

    @Column(name = "Region", length = 255)
    private String region;

    @Column(name = "GPS_Lat", precision = 10, scale = 7)
    private BigDecimal gpsLat;

    @Column(name = "GPS_Long", precision = 10, scale = 7)
    private BigDecimal gpsLong;

    @Column(name = "OwnerName", length = 255)
    private String ownerName;

    @Column(name = "OwnerPhone", length = 50)
    private String ownerPhone;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;
}