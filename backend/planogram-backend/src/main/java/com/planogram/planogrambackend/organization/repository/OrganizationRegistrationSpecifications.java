package com.planogram.planogrambackend.organization.repository;

import com.planogram.planogrambackend.common.paging.SearchPredicates;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.organization.entity.OrganizationRegistration;
import com.planogram.planogrambackend.organization.entity.RegistrationStatus;
import org.springframework.data.jpa.domain.Specification;

public final class OrganizationRegistrationSpecifications {
    private OrganizationRegistrationSpecifications() {}

    public static Specification<OrganizationRegistration> matching(StatusPageQuery query) {
        RegistrationStatus status = query.statusFilter(RegistrationStatus.class);
        return (root, criteria, builder) -> builder.and(
                status == null ? builder.conjunction() : builder.equal(root.get("status"), status),
                SearchPredicates.containsAny(builder, query.getSearch(),
                        root.get("orgName"), root.get("contactName"), root.get("contactEmail")));
    }
}
