package com.planogram.planogrambackend.competitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "ORGANIZATION_COMPETITOR_PRODUCT")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationCompetitorProduct {

    @EmbeddedId
    private OrganizationCompetitorProductId id;

    @Column(
            name = "IsActive",
            nullable = false
    )
    private Boolean isActive = true;

    @Column(
            name = "CreatedAt",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    @Column(
            name = "UpdatedAt",
            nullable = false
    )
    private LocalDateTime updatedAt;
}