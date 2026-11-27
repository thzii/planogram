package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import lombok.RequiredArgsConstructor;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
final class InspectionSnapshotFactory {

    InspectionSnapshot captureSnapshot(
            com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse planogram,
            com.planogram.planogrambackend.store.entity.Store store,
            Instant capturedAt) {
        InspectionSnapshot snapshot = new InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");
        snapshot.setCapturedAt(capturedAt);
        snapshot.setStoreId(store.getStoreId());
        snapshot.setStoreCode(store.getStoreCode());
        snapshot.setStoreName(store.getStoreName());
        snapshot.setPlanogramId(planogram.getPlanogramId());
        snapshot.setPlanogramCode(planogram.getCode());
        snapshot.setPlanogramName(planogram.getName());
        snapshot.setPlanogramDescription(planogram.getDescription());
        snapshot.setZoneCode(planogram.getZoneCode());
        snapshot.setZoneName(planogram.getZoneName());
        snapshot.setValidFrom(planogram.getValidFrom());
        snapshot.setValidTo(planogram.getValidTo());
        snapshot.setPlanogramStatus(planogram.getStatus());
        if (planogram.getLayout() != null) {
            snapshot.setLayout(new InspectionSnapshot.LayoutSnapshot(
                    planogram.getLayout().getRows(), planogram.getLayout().getColumns()));
        }
        List<InspectionSnapshot.ProductBlockSnapshot> blocks = new ArrayList<>();
        if (planogram.getProducts() != null) {
            for (var product : planogram.getProducts()) {
                blocks.add(new InspectionSnapshot.ProductBlockSnapshot(
                        product.getPlanogramProductId(), product.getProductId(), product.getSkuCode(),
                        product.getProductName(), product.getExpectedQuantity(), product.getExpectedRow(),
                        product.getExpectedOrder(), product.getExpectedPosition()));
            }
        }
        snapshot.setProducts(List.copyOf(blocks));
        snapshot.setCompetitorProductIds(planogram.getCompetitorProducts() == null ? List.of()
                : planogram.getCompetitorProducts().stream()
                        .map(product -> product.getCompetitorProductId()).filter(java.util.Objects::nonNull).toList());
        snapshot.setCompliancePolicy(com.planogram.planogrambackend.planogram.document.CompliancePolicy.copyOf(planogram.getCompliancePolicy()));
        snapshot.setKpiRules(copyMap(planogram.getKpiRules()));
        snapshot.setTargetMetrics(copyMap(planogram.getTargetMetrics()));
        return snapshot;
    }

    Map<String, Object> copyMap(Map<String, Object> source) {
        return source == null ? Map.of() : new LinkedHashMap<>(source);
    }
}
