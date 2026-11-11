package com.planogram.planogrambackend.planogram.repository;

import com.planogram.planogrambackend.common.paging.SearchPredicates;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class PlanogramSpecifications {
    private PlanogramSpecifications() {}

    public static Specification<Planogram> matching(PlanogramPageQuery query, String orgId,
                                                    List<String> allowedStoreIds) {
        PlanogramStatus status = query.statusFilter(PlanogramStatus.class);
        return (root, criteria, builder) -> {
            var predicates = new ArrayList<Predicate>();
            var store = root.get("store");
            predicates.add(builder.equal(store.get("orgId"), orgId));
            if (allowedStoreIds != null) {
                predicates.add(allowedStoreIds.isEmpty() ? builder.disjunction()
                        : store.get("storeId").in(allowedStoreIds));
            }
            if (!query.getStoreId().isEmpty()) {
                predicates.add(builder.equal(store.get("storeId"), query.getStoreId()));
            }
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            predicates.add(SearchPredicates.containsAny(builder, query.getSearch(),
                    root.get("name"), root.get("code")));
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
