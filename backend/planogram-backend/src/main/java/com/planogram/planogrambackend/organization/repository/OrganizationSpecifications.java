package com.planogram.planogrambackend.organization.repository;

import com.planogram.planogrambackend.common.paging.SearchPredicates;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import org.springframework.data.jpa.domain.Specification;

public final class OrganizationSpecifications {
    private OrganizationSpecifications() {}

    public static Specification<Organization> matching(StatusPageQuery query) {
        OrganizationStatus status = query.statusFilter(OrganizationStatus.class);
        return (root, criteria, builder) -> builder.and(
                status == null ? builder.conjunction() : builder.equal(root.get("status"), status),
                SearchPredicates.containsAny(builder, query.getSearch(),
                        root.get("orgName"), root.get("contactName"), root.get("contactEmail")));
    }
}
