package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import static com.planogram.planogrambackend.planogram.service.PlanogramValidator.*;
import static com.planogram.planogrambackend.planogram.service.PlanogramConfigMapper.*;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class PlanogramCommands {
    private final PlanogramRepository planogramRepository;
    private final PlanogramProductRepository planogramProductRepository;
    private final PlanogramConfigRepository configRepository;
    private final PlanogramMapper planogramMapper;
    private final PlanogramResponseAssembler responseAssembler;
    private final StoreAccessService storeAccessService;
    private final PlanogramLifecyclePolicy lifecyclePolicy;
    private final PlanogramResources resources;

    public PlanogramResponse createPlanogram(
            PlanogramRequest request
    ) {

        String orgId = resources.getCurrentOrgId();

        validateRequest(request);
        resources.validatePolicyReferences(request, orgId);

        if (parseStatus(request.getStatus()) != PlanogramStatus.DRAFT) {
            throw lifecyclePolicy.lifecycleConflict("New Planograms must start in DRAFT status");
        }

        Store store = resources.validateStore(
                request.getStoreId(),
                orgId
        );

        Map<String, Product> products = resources.validateProducts(
                request.getProducts(),
                orgId,
                Map.of()
        );

        validateCompetitorProducts(
                request.getCompetitorProducts()
        );

        if (planogramRepository.existsByStoreStoreIdAndCode(
                store.getStoreId(),
                request.getCode()
        )) {

            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_PLANOGRAM_CODE",
                    "Planogram code already exists in this Store");
        }

        String planogramId =
                UUID.randomUUID().toString();

        Planogram planogram =
                planogramMapper.toEntity(request);

        planogram.setPlanogramId(planogramId);
        String actor = storeAccessService.currentUserId();
        planogram.setStore(store);
        planogram.setStatus(parseStatus(request.getStatus()));
        planogram.setCreatedBy(actor);

        Planogram savedPlanogram =
                planogramRepository.save(planogram);

        resources.savePlanogramProducts(
                savedPlanogram,
                request.getProducts(),
                products,
                actor
        );

        PlanogramConfig config =
                buildConfig(
                        planogramId,
                        orgId,
                        request
                );

        PlanogramConfig savedConfig =
                configRepository.save(config);

        return responseAssembler.buildResponse(
                savedPlanogram,
                savedConfig,
                orgId
        );
    }

    public PlanogramResponse updatePlanogram(
            String id,
            PlanogramRequest request
    ) {

        String orgId = resources.getCurrentOrgId();

        Planogram planogram = planogramRepository.findByPlanogramIdAndStoreOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planogram not found"));

        // A reassignment in the request cannot bypass the current store boundary.
        storeAccessService.assertCanAccessStore(planogram.getStore());

        if (planogram.getStatus() != PlanogramStatus.DRAFT
                && planogram.getStatus() != PlanogramStatus.INACTIVE) {
            throw lifecyclePolicy.lifecycleConflict("Only DRAFT or INACTIVE Planograms can be edited");
        }

        validateRequest(request);
        resources.validatePolicyReferences(request, orgId);

        if (parseStatus(request.getStatus()) != planogram.getStatus()) {
            throw lifecyclePolicy.lifecycleConflict("Use the status action to change Planogram status");
        }

        Store targetStore = resources.validateStore(
                request.getStoreId(),
                orgId
        );

        Map<String, Long> existingProductOccurrences = planogramProductRepository
                .findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc(id)
                .stream()
                .collect(Collectors.groupingBy(
                        PlanogramProduct::getProductId,
                        Collectors.counting()
                ));

        Map<String, Product> products = resources.validateProducts(
                request.getProducts(),
                orgId,
                existingProductOccurrences
        );

        validateCompetitorProducts(
                request.getCompetitorProducts()
        );

        boolean codeUsed =
                planogramRepository
                        .existsByStoreStoreIdAndCodeAndPlanogramIdNot(
                                targetStore.getStoreId(),
                                request.getCode(),
                                id
                        );

        if (codeUsed) {

            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_PLANOGRAM_CODE",
                    "Planogram code already exists in this Store");
        }

        planogramMapper.updateEntityFromRequest(
                request,
                planogram
        );

        planogram.setPlanogramId(id);
        planogram.setStore(targetStore);
        planogram.setStatus(parseStatus(request.getStatus()));
        String actor = storeAccessService.currentUserId();
        planogram.setUpdatedBy(actor);

        Planogram updatedPlanogram =
                planogramRepository.save(planogram);

        planogramProductRepository
                .deleteAllByPlanogramPlanogramId(id);

        resources.savePlanogramProducts(
                updatedPlanogram,
                request.getProducts(),
                products,
                actor
        );

        PlanogramConfig config =
                configRepository
                        .findByPlanogramIdAndOrgId(
                                id,
                                orgId
                        )
                        .orElseGet(
                                PlanogramConfig::new
                        );

        updateConfig(
                config,
                id,
                orgId,
                request
        );

        PlanogramConfig updatedConfig =
                configRepository.save(config);

        return responseAssembler.buildResponse(
                updatedPlanogram,
                updatedConfig,
                orgId
        );
    }

    public PlanogramResponse updateStatus(String id, String status) {
        String orgId = resources.getCurrentOrgId();
        Planogram planogram = resources.findAccessiblePlanogram(id, orgId);
        PlanogramStatus target = parseStatus(status);
        PlanogramStatus current = planogram.getStatus();
        if (target == current) {
            PlanogramConfig config = configRepository.findByPlanogramIdAndOrgId(id, orgId).orElse(null);
            return responseAssembler.buildResponse(planogram, config, orgId);
        }
        if (!lifecyclePolicy.allowedTransition(current, target)) {
            throw lifecyclePolicy.lifecycleConflict("Planogram cannot transition from " + current + " to " + target);
        }
        if (target == PlanogramStatus.ACTIVE) {
            lifecyclePolicy.validateActivation(planogram, orgId);
        }
        if (target == PlanogramStatus.EXPIRED
                && (planogram.getValidTo() == null || planogram.getValidTo().isAfter(LocalDate.now()))) {
            throw lifecyclePolicy.lifecycleConflict("Planogram can be marked EXPIRED only after ValidTo");
        }
        planogram.setStatus(target);
        planogram.setUpdatedBy(storeAccessService.currentUserId());
        Planogram saved = planogramRepository.save(planogram);
        PlanogramConfig config = configRepository.findByPlanogramIdAndOrgId(id, orgId).orElse(null);
        return responseAssembler.buildResponse(saved, config, orgId);
    }
}
