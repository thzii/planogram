package com.planogram.planogrambackend.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/** Shared mapping only for tables that physically contain an OrgID column. */
@MappedSuperclass
@Getter
@Setter
public abstract class OrganizationOwnedEntity extends BaseEntity {

    @Column(name = "OrgID", nullable = false, length = 64)
    private String orgId;
}
