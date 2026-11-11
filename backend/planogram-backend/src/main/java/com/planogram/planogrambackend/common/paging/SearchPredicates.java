package com.planogram.planogrambackend.common.paging;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Arrays;
import java.util.Locale;

public final class SearchPredicates {
    private SearchPredicates() {}

    @SafeVarargs
    public static Predicate containsAny(CriteriaBuilder builder, String search, Expression<String>... fields) {
        if (search == null || search.isBlank()) return builder.conjunction();
        String pattern = "%" + search.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return builder.or(Arrays.stream(fields)
                .map(field -> builder.like(builder.lower(builder.coalesce(field, "")), pattern, '\\'))
                .toArray(Predicate[]::new));
    }
}
