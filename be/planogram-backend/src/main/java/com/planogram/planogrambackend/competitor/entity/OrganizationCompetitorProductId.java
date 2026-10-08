package com.planogram.planogrambackend.competitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationCompetitorProductId implements Serializable {

    @Column(
            name = "OrgID",
            length = 36,
            nullable = false
    )
    private String orgId;

    @Column(
            name = "CompetitorProductID",
            length = 36,
            nullable = false
    )
    private String competitorProductId;
}