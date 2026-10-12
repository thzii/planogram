package com.planogram.planogrambackend.competitor.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Legacy compatibility model; intentionally excluded from JPA. */
@Deprecated(forRemoval = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationCompetitorProduct {
    private OrganizationCompetitorProductId id;
    private Boolean isActive = true;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
