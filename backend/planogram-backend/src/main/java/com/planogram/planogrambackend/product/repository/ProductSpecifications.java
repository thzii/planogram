package com.planogram.planogrambackend.product.repository;

import com.planogram.planogrambackend.common.paging.SearchPredicates;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.product.entity.Product;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;

public final class ProductSpecifications {
    private ProductSpecifications() {}

    public static Specification<Product> matching(StatusPageQuery query, String orgId) {
        Boolean active = query.activeFilter();
        return (root, criteria, builder) -> {
            var predicates = new ArrayList<Predicate>();
            predicates.add(builder.equal(root.get("orgId"), orgId));
            if (active != null) predicates.add(builder.equal(root.get("isActive"), active));
            predicates.add(SearchPredicates.containsAny(builder, query.getSearch(),
                    root.get("productName"), root.get("skuCode"),
                    root.join("category", JoinType.LEFT).get("categoryName")));
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
