package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.document.PlanogramLayout;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Builds Mongo configuration while the service owns write ordering. */
public final class PlanogramConfigMapper {
    private PlanogramConfigMapper() {}

    public static PlanogramConfig buildConfig(
            String planogramId,
            String orgId,
            PlanogramRequest request
    ) {

        PlanogramConfig config =
                new PlanogramConfig();

        config.setId(
                UUID.randomUUID().toString()
        );

        updateConfig(
                config,
                planogramId,
                orgId,
                request
        );

        return config;
    }

    public static void updateConfig(
            PlanogramConfig config,
            String planogramId,
            String orgId,
            PlanogramRequest request
    ) {

        config.setPlanogramId(planogramId);
        config.setOrgId(orgId);

        PlanogramLayout layout =
                new PlanogramLayout();

        layout.setRows(
                request.getLayout().getRows()
        );

        layout.setColumns(
                request.getLayout().getColumns()
        );

        config.setLayout(layout);
        config.setCompliancePolicy(com.planogram.planogrambackend.planogram.document.CompliancePolicy.copyOf(request.getCompliancePolicy()));

        config.setCompetitorProducts(
                new ArrayList<>(
                        safeList(
                                request.getCompetitorProducts()
                        )
                )
        );

        config.setKpiRules(
                request.getKpiRules() != null
                        ? request.getKpiRules()
                        : Collections.emptyMap()
        );

        config.setTargetMetrics(
                request.getTargetMetrics() != null
                        ? request.getTargetMetrics()
                        : Collections.emptyMap()
        );
    }

    public static PlanogramRequest duplicateConfigRequest(Planogram duplicate,
                                                     List<PlanogramProductRequest> blocks,
                                                     PlanogramConfig sourceConfig) {
        PlanogramRequest request = new PlanogramRequest();
        request.setStoreId(duplicate.getStoreId());
        request.setCode(duplicate.getCode());
        request.setName(duplicate.getName());
        request.setValidFrom(duplicate.getValidFrom());
        request.setValidTo(duplicate.getValidTo());
        request.setStatus(PlanogramStatus.DRAFT.name());
        request.setProducts(blocks);
        com.planogram.planogrambackend.planogram.dto.request.PlanogramLayoutRequest layout =
                new com.planogram.planogrambackend.planogram.dto.request.PlanogramLayoutRequest();
        if (sourceConfig != null && sourceConfig.getLayout() != null) {
            layout.setRows(sourceConfig.getLayout().getRows());
            layout.setColumns(sourceConfig.getLayout().getColumns());
        } else {
            layout.setRows(Math.max(1, blocks.stream().map(PlanogramProductRequest::getExpectedRow)
                    .filter(java.util.Objects::nonNull).max(Integer::compareTo).orElse(1)));
            layout.setColumns(Math.max(1, blocks.stream().map(PlanogramProductRequest::getExpectedOrder)
                    .filter(java.util.Objects::nonNull).max(Integer::compareTo).orElse(1)));
        }
        request.setLayout(layout);
        request.setCompliancePolicy(com.planogram.planogrambackend.planogram.document.CompliancePolicy.copyOf(sourceConfig == null ? null : sourceConfig.getCompliancePolicy()));
        request.setCompetitorProducts(sourceConfig != null ? sourceConfig.getCompetitorProducts() : List.of());
        request.setKpiRules(sourceConfig != null ? sourceConfig.getKpiRules() : Map.of());
        request.setTargetMetrics(sourceConfig != null ? sourceConfig.getTargetMetrics() : Map.of());
        return request;
    }
    private static <T> List<T> safeList(
            List<T> list
    ) {

        return list == null
                ? Collections.emptyList()
                : list;
    }
}
