package com.planogram.planogrambackend.planogram.entity;

import com.planogram.planogrambackend.common.entity.OrganizationOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "planogram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Planogram extends OrganizationOwnedEntity {

    @Id
    @Column(name = "PlanogramID", length = 36, nullable = false)
    private String planogramId;

    @Column(name = "StoreID", length = 36, nullable = false)
    private String storeId;

    @Column(name = "BrandID", length = 36)
    private String brandId;

    @Column(name = "Code", nullable = false, length = 100)
    private String code;

    @Column(name = "Name", nullable = false, length = 255)
    private String name;

    @Column(name = "ZoneCode", length = 100)
    private String zoneCode;

    @Column(name = "ZoneName", length = 255)
    private String zoneName;

    @Column(name = "ValidFrom")
    private LocalDate validFrom;

    @Column(name = "ValidTo")
    private LocalDate validTo;

    @Column(name = "Status", nullable = false, length = 50)
    private String status;

    @Column(name = "CreatedBy", nullable = false, length = 36)
    private String createdBy;
}
