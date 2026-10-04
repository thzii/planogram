package com.planogram.planogrambackend.store.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "organization_store")
@IdClass(OrganizationStoreId.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationStore {

    @Id
    @Column(name = "OrgID", length = 36, nullable = false)
    private String orgId;

    @Id
    @Column(name = "StoreID", length = 36, nullable = false)
    private String storeId;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;

    @Column(name = "CreatedAt", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "UpdatedAt")
    private LocalDateTime updatedAt;
}