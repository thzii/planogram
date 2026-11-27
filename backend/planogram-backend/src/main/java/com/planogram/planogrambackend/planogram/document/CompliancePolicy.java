package com.planogram.planogrambackend.planogram.document;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Versioned relative-position audit policy, frozen in every new inspection. */
@Data
public class CompliancePolicy {
    private String policyVersion = "relative-v1";
    private String facingMode = "EXACT";
    private List<String> allowedProductIds = new ArrayList<>();
    private List<AdjacencyRule> adjacencyRules = new ArrayList<>();

    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        throw new IllegalArgumentException("Unsupported compliance policy field");
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class AdjacencyRule {
        private Integer row;
        private Integer leftOrder;
        private Integer rightOrder;
        @JsonAnySetter
        public void rejectUnknown(String key, Object value) {
            throw new IllegalArgumentException("Unsupported adjacency rule field");
        }
    }

    public static CompliancePolicy copyOf(CompliancePolicy source) {
        CompliancePolicy copy = new CompliancePolicy();
        if (source == null) return copy;
        copy.setPolicyVersion(source.getPolicyVersion());
        copy.setFacingMode(source.getFacingMode());
        copy.setAllowedProductIds(source.getAllowedProductIds() == null ? null : new ArrayList<>(source.getAllowedProductIds()));
        copy.setAdjacencyRules(source.getAdjacencyRules() == null ? null : source.getAdjacencyRules().stream()
                .map(r -> r == null ? null : new AdjacencyRule(r.getRow(), r.getLeftOrder(), r.getRightOrder())).toList());
        return copy;
    }

    public void validate(Set<String> positions) {
        if (!"relative-v1".equals(policyVersion) || !("EXACT".equals(facingMode) || "MINIMUM".equals(facingMode))
                || allowedProductIds == null || adjacencyRules == null
                || allowedProductIds.size() > 1000 || adjacencyRules.size() > 1000
                || allowedProductIds.stream().anyMatch(p -> p == null || p.isBlank())
                || new HashSet<>(allowedProductIds).size() != allowedProductIds.size()) {
            throw new IllegalArgumentException("Invalid compliance policy");
        }
        Set<String> seen = new HashSet<>();
        for (var rule : adjacencyRules) {
            if (rule == null || rule.getRow() == null || rule.getLeftOrder() == null || rule.getRightOrder() == null
                    || rule.getRow() <= 0 || rule.getLeftOrder() <= 0
                    || rule.getRightOrder() != rule.getLeftOrder() + 1
                    || !positions.contains(rule.getRow() + ":" + rule.getLeftOrder())
                    || !positions.contains(rule.getRow() + ":" + rule.getRightOrder())
                    || !seen.add(rule.getRow() + ":" + rule.getLeftOrder())) {
                throw new IllegalArgumentException("Invalid adjacency rule");
            }
        }
    }
}
