package com.planogram.planogrambackend.store.repository;

import com.planogram.planogrambackend.common.paging.SearchPredicates;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.store.entity.Store;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;

public final class StoreSpecifications {
    private StoreSpecifications() {}

    public static Specification<Store> matching(StatusPageQuery query, String orgId, java.util.List<String> allowedStoreIds) {
        Boolean active = query.activeFilter();
        return (root, criteria, builder) -> {
            var predicates = new ArrayList<Predicate>();
            predicates.add(builder.equal(root.get("orgId"), orgId));
            if (allowedStoreIds != null) {
                predicates.add(allowedStoreIds.isEmpty() ? builder.disjunction()
                        : root.get("storeId").in(allowedStoreIds));
            }
            if (active != null) predicates.add(builder.equal(root.get("isActive"), active));
            predicates.add(SearchPredicates.containsAny(builder, query.getSearch(),
                    root.get("storeName"), root.get("storeCode"), root.get("region"), root.get("address")));
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
