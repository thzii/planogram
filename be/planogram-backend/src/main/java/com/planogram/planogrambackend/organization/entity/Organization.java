package com.planogram.planogrambackend.organization.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "ORGANIZATION")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Organization {

    @Id
    @Column(name = "OrgID", length = 36)
    private String orgId;

    @Column(name = "OrgName", nullable = false)
    private String orgName;

    @Column(name = "ContactEmail")
    private String contactEmail;

    @Column(name = "ContactPhone", length = 50)
    private String contactPhone;

    @Column(name = "SubscriptionPlan", nullable = false, length = 50)
    private String subscriptionPlan;

    @Column(name = "Status", nullable = false, length = 50)
    private String status;

    @CreatedDate
    @Column(name = "CreatedAt", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "UpdatedAt")
    private LocalDateTime updatedAt;
}


