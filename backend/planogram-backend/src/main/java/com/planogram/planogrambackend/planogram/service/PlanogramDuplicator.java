package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.planogram.planogrambackend.planogram.service.PlanogramValidator.*;
import static com.planogram.planogrambackend.planogram.service.PlanogramConfigMapper.*;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class PlanogramDuplicator {
    private final PlanogramRepository planogramRepository;
    private final PlanogramProductRepository planogramProductRepository;
    private final PlanogramConfigRepository configRepository;
    private final PlanogramResponseAssembler responseAssembler;
    private final StoreAccessService storeAccessService;
    private final PlanogramResources resources;

    public PlanogramResponse duplicatePlanogram(String id, DuplicatePlanogramRequest request) {
        String orgId = resources.getCurrentOrgId();
        Planogram source = resources.findAccessiblePlanogram(id, orgId);
        if (request == null || resources.isBlank(request.getCode()) || resources.isBlank(request.getName())) {
            throw invalidPlanogram("New Planogram code and name are required");
        }
        String code = request.getCode().trim();
        String name = request.getName().trim();
        if (planogramRepository.existsByStoreStoreIdAndCode(source.getStoreId(), code)) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_PLANOGRAM_CODE",
                    "Planogram code already exists in this Store");
        }

        List<PlanogramProduct> sourceBlocks = planogramProductRepository
                .findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc(id);
        List<PlanogramProductRequest> copiedBlocks = sourceBlocks.stream().map(block -> {
            PlanogramProductRequest copied = new PlanogramProductRequest();
            copied.setProductId(block.getProductId());
            copied.setExpectedQuantity(block.getExpectedQuantity());
            copied.setExpectedRow(block.getExpectedRow());
            copied.setExpectedOrder(block.getExpectedOrder());
            copied.setExpectedPosition(block.getExpectedPosition());
            return copied;
        }).toList();
        Map<String, Product> copiedProducts = resources.validateDuplicateProducts(copiedBlocks, orgId);
        PlanogramConfig sourceConfig = configRepository.findByPlanogramIdAndOrgId(id, orgId).orElse(null);

        Planogram duplicate = new Planogram();
        duplicate.setPlanogramId(UUID.randomUUID().toString());
        duplicate.setStore(source.getStore());
        duplicate.setCode(code);
        duplicate.setName(name);
        duplicate.setDescription(source.getDescription());
        duplicate.setZoneCode(source.getZoneCode());
        duplicate.setZoneName(source.getZoneName());
        duplicate.setValidFrom(source.getValidFrom());
        duplicate.setValidTo(source.getValidTo());
        duplicate.setStatus(PlanogramStatus.DRAFT);
        String actor = storeAccessService.currentUserId();
        duplicate.setCreatedBy(actor);
        duplicate = planogramRepository.save(duplicate);
        resources.savePlanogramProducts(duplicate, copiedBlocks, copiedProducts, actor);

        PlanogramRequest configRequest = duplicateConfigRequest(duplicate, copiedBlocks, sourceConfig);
        PlanogramConfig duplicateConfig = configRepository.save(
                buildConfig(duplicate.getPlanogramId(), orgId, configRequest));
        return responseAssembler.buildResponse(duplicate, duplicateConfig, orgId);
    }
}
