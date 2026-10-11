package com.planogram.planogrambackend.competitor.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Legacy compatibility key; intentionally not a JPA embeddable. */
@Deprecated(forRemoval = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationCompetitorProductId implements Serializable {
    private String orgId;
    private String competitorProductId;
}
