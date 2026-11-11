package com.planogram.planogrambackend.auth.repository;

import com.planogram.planogrambackend.common.paging.SearchPredicates;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.auth.entity.User;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;

public final class UserSpecifications {
    private UserSpecifications() {}

    public static Specification<User> matching(StatusPageQuery query, String orgId) {
        Boolean active = query.activeFilter();
        return (root, criteria, builder) -> {
            var predicates = new ArrayList<Predicate>();
            predicates.add(builder.equal(root.get("orgId"), orgId));
            if (active != null) predicates.add(builder.equal(root.get("isActive"), active));
            predicates.add(SearchPredicates.containsAny(builder, query.getSearch(),
                    root.get("fullName"), root.get("username"), root.get("email")));
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
