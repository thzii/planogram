package com.planogram.planogrambackend.organization.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "organization_registration")
@Getter @Setter @NoArgsConstructor
public class OrganizationRegistration extends BaseEntity {
    @Id @Column(name = "RegistrationID", length = 64, nullable = false)
    private String registrationId;
    @Column(name = "OrgName", length = 255, nullable = false)
    private String orgName;
    @Column(name = "ContactName", length = 150, nullable = false)
    private String contactName;
    @Column(name = "ContactEmail", length = 255, nullable = false)
    private String contactEmail;
    @Column(name = "ContactPhone", length = 30)
    private String contactPhone;
    @Enumerated(EnumType.STRING) @Column(name = "RequestedPlan", nullable = false)
    private SubscriptionPlan requestedPlan = SubscriptionPlan.TRIAL;
    @Enumerated(EnumType.STRING) @Column(name = "Status", nullable = false)
    private RegistrationStatus status = RegistrationStatus.PENDING;
    @Column(name = "ReviewedBy", length = 64)
    private String reviewedBy;
    @Column(name = "ReviewedAt")
    private LocalDateTime reviewedAt;
    @Column(name = "RejectionReason", columnDefinition = "TEXT")
    private String rejectionReason;
}
