package com.planogram.planogrambackend.organization.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "organization")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Organization extends BaseEntity {

    @Id
    @Column(name = "OrgID", nullable = false, length = 64)
    private String orgId;

    @Column(name = "OrgName", nullable = false, length = 255)
    private String orgName;

    @Column(name = "ContactName", length = 150)
    private String contactName;

    @Column(name = "ContactEmail", length = 255)
    private String contactEmail;

    @Column(name = "ContactPhone", length = 30)
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "SubscriptionPlan", nullable = false)
    private SubscriptionPlan subscriptionPlan = SubscriptionPlan.TRIAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false)
    private OrganizationStatus status = OrganizationStatus.ACTIVE;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;
}


