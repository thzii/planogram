package com.planogram.planogrambackend.planogram;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.planogram.planogrambackend.planogram.document.CompliancePolicy;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramLayoutRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.service.PlanogramValidator;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CompliancePolicyTest {
    @Test void exactAndMinimumModesAreExplicitlySupported() {
        var policy = new CompliancePolicy();
        assertDoesNotThrow(() -> policy.validate(Set.of("1:1", "1:2")));
        policy.setFacingMode("MINIMUM");
        policy.setAdjacencyRules(List.of(new CompliancePolicy.AdjacencyRule(1, 1, 2)));
        assertDoesNotThrow(() -> policy.validate(Set.of("1:1", "1:2")));
    }
    @Test void adjacencyCannotReferToAbsentOrNonconsecutiveBlocks() {
        var policy = new CompliancePolicy();
        policy.setAdjacencyRules(List.of(new CompliancePolicy.AdjacencyRule(1, 1, 3)));
        assertThrows(IllegalArgumentException.class, () -> policy.validate(Set.of("1:1", "1:3")));
        policy.setAdjacencyRules(List.of(new CompliancePolicy.AdjacencyRule(1, 1, 2)));
        assertThrows(IllegalArgumentException.class, () -> policy.validate(Set.of("1:1")));
    }
    @Test void unsupportedRulesAndVersionsAreNotSilentlyIgnored() {
        assertThrows(Exception.class, () -> new ObjectMapper().readValue("{\"inventedRule\":true}", CompliancePolicy.class));
        var policy = new CompliancePolicy();
        policy.setPolicyVersion("future-version");
        assertThrows(IllegalArgumentException.class, () -> policy.validate(Set.of()));
    }
    @Test void snapshotPolicyCopiesMutableCollectionsAndRules() {
        var source = new CompliancePolicy();
        source.setAllowedProductIds(new ArrayList<>(List.of("product-1")));
        source.setAdjacencyRules(new ArrayList<>(List.of(new CompliancePolicy.AdjacencyRule(1, 1, 2))));
        var snapshot = CompliancePolicy.copyOf(source);
        source.getAllowedProductIds().clear();
        source.getAdjacencyRules().getFirst().setRightOrder(9);
        assertEquals(List.of("product-1"), snapshot.getAllowedProductIds());
        assertEquals(2, snapshot.getAdjacencyRules().getFirst().getRightOrder());
    }
    @Test void newAuditPolicyRejectsZeroOrUnknownFacingRequirements() {
        var request = new PlanogramRequest();
        request.setStoreId("store"); request.setCode("plan"); request.setName("Plan");
        request.setStatus("DRAFT"); request.setValidFrom(LocalDate.of(2026, 11, 27));
        var layout = new PlanogramLayoutRequest(); layout.setRows(1); layout.setColumns(1); request.setLayout(layout);
        var block = new PlanogramProductRequest(); block.setProductId("product-1");
        block.setExpectedRow(1); block.setExpectedOrder(1); block.setExpectedQuantity(0);
        request.setProducts(List.of(block)); request.setCompliancePolicy(new CompliancePolicy());
        assertThrows(RuntimeException.class, () -> PlanogramValidator.validateRequest(request));
        block.setExpectedQuantity(null);
        assertThrows(RuntimeException.class, () -> PlanogramValidator.validateRequest(request));
        block.setExpectedQuantity(1);
        assertDoesNotThrow(() -> PlanogramValidator.validateRequest(request));
    }
}
