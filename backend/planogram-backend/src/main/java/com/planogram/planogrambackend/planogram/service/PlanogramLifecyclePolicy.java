package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PlanogramLifecyclePolicy {
    private final StoreAccessService storeAccessService;
    private final PlanogramConfigRepository configRepository;
    private final PlanogramProductRepository planogramProductRepository;
    private final ProductRepository productRepository;

    public boolean allowedTransition(PlanogramStatus current, PlanogramStatus target) {
        return switch (current) {
            case DRAFT -> target == PlanogramStatus.ACTIVE || target == PlanogramStatus.INACTIVE;
            case ACTIVE -> target == PlanogramStatus.INACTIVE || target == PlanogramStatus.EXPIRED;
            case INACTIVE -> target == PlanogramStatus.DRAFT || target == PlanogramStatus.ACTIVE;
            case EXPIRED -> target == PlanogramStatus.DRAFT;
        };
    }

    public void validateActivation(Planogram planogram, String orgId) {
        storeAccessService.requireAccessibleStore(planogram.getStoreId(), true);
        LocalDate today = LocalDate.now();
        if (planogram.getValidFrom() == null || planogram.getValidFrom().isAfter(today)
                || (planogram.getValidTo() != null && planogram.getValidTo().isBefore(today))) {
            throw lifecycleConflict("Planogram validity dates must include today before activation");
        }
        PlanogramConfig config = configRepository.findByPlanogramIdAndOrgId(
                planogram.getPlanogramId(), orgId).orElse(null);
        if (config == null || config.getLayout() == null
                || config.getLayout().getRows() == null || config.getLayout().getRows() <= 0
                || config.getLayout().getColumns() == null || config.getLayout().getColumns() <= 0) {
            throw lifecycleConflict("Planogram layout is required before activation");
        }
        List<PlanogramProduct> blocks = planogramProductRepository
                .findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc(
                        planogram.getPlanogramId());
        if (blocks.isEmpty()) {
            throw lifecycleConflict("At least one Product block is required before activation");
        }
        Set<String> occupied = new HashSet<>();
        for (PlanogramProduct block : blocks) {
            if (block.getExpectedRow() == null || block.getExpectedRow() <= 0
                    || block.getExpectedOrder() == null || block.getExpectedOrder() <= 0
                    || block.getExpectedRow() > config.getLayout().getRows()
                    || block.getExpectedOrder() > config.getLayout().getColumns()
                    || !occupied.add(block.getExpectedRow() + ":" + block.getExpectedOrder())) {
                throw lifecycleConflict("Planogram block layout is invalid");
            }
            if (block.getExpectedQuantity() == null || block.getExpectedQuantity() <= 0) {
                throw lifecycleConflict("Every required block needs a positive expected facing count");
            }
            Product product = productRepository.findByProductIdAndOrgId(block.getProductId(), orgId)
                    .orElseThrow(() -> lifecycleConflict("Planogram contains an unavailable Product"));
            if (!Boolean.TRUE.equals(product.getIsActive())) {
                throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_INACTIVE",
                        "All Products must be active before Planogram activation");
            }
        }
        try {
            var policy = com.planogram.planogrambackend.planogram.document.CompliancePolicy.copyOf(config.getCompliancePolicy());
            policy.validate(occupied);
            for (String productId : policy.getAllowedProductIds()) {
                var product = productRepository.findByProductIdAndOrgId(productId, orgId)
                        .orElseThrow(() -> lifecycleConflict("Planogram contains an unavailable Product"));
                if (!Boolean.TRUE.equals(product.getIsActive())) {
                    throw lifecycleConflict("Permitted additional products must be active");
                }
            }
        } catch (IllegalArgumentException e) { throw lifecycleConflict(e.getMessage()); }
    }

    public ApiException lifecycleConflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_PLANOGRAM_STATUS_TRANSITION", message);
    }
}
