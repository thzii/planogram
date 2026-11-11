package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramSpecifications;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.planogram.planogrambackend.planogram.service.PlanogramValidator.*;
import static com.planogram.planogrambackend.planogram.service.PlanogramConfigMapper.*;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PlanogramServiceImpl implements PlanogramService {

    private final PlanogramRepository planogramRepository;

    private final PlanogramProductRepository planogramProductRepository;

    private final PlanogramConfigRepository configRepository;

    private final PlanogramMapper planogramMapper;

    private final ProductRepository productRepository;

    private final PlanogramResponseAssembler responseAssembler;

    private final StoreAccessService storeAccessService;

    private final PlanogramLifecyclePolicy lifecyclePolicy;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlanogramResponse> getPlanogramsPage(PlanogramPageQuery query) {
        query.validate();
        String orgId = getCurrentOrgId();
        List<String> allowedStores = storeAccessService.hasOrganizationWideAccess()
                ? null : storeAccessService.getAccessibleStoreIds();
        if (!query.getStoreId().isEmpty()) storeAccessService.requireVisibleStore(query.getStoreId());
        return PageResponse.from(planogramRepository.findAll(
                PlanogramSpecifications.matching(query, orgId, allowedStores),
                query.toPageable("planogramId", "name")).map(planogram -> responseAssembler.buildResponse(planogram,
                        configRepository.findByPlanogramIdAndOrgId(planogram.getPlanogramId(), orgId).orElse(null), orgId)));
    }

    @Override
    @Transactional
    public PlanogramResponse createPlanogram(
            PlanogramRequest request
    ) {

        String orgId = getCurrentOrgId();

        validateRequest(request);

        if (parseStatus(request.getStatus()) != PlanogramStatus.DRAFT) {
            throw lifecyclePolicy.lifecycleConflict("New Planograms must start in DRAFT status");
        }

        Store store = validateStore(
                request.getStoreId(),
                orgId
        );

        Map<String, Product> products = validateProducts(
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

        savePlanogramProducts(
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

    @Override
    @Transactional(readOnly = true)
    public List<PlanogramResponse> getAllPlanograms() {

        return getPlanograms(null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanogramResponse> getPlanograms(String storeId, String status, String search) {

        String orgId = getCurrentOrgId();

        List<String> accessibleStoreIds = storeAccessService.getAccessibleStoreIds();
        if (!isBlank(storeId) && !accessibleStoreIds.contains(storeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed");
        }
        PlanogramStatus statusFilter = isBlank(status) ? null : parseStatus(status);
        String searchFilter = isBlank(search) ? null : search.trim().toLowerCase(Locale.ROOT);
        return planogramRepository
                .findAllByStoreStoreIdIn(accessibleStoreIds)
                .stream()
                .filter(planogram -> isBlank(storeId) || storeId.equals(planogram.getStoreId()))
                .filter(planogram -> statusFilter == null || statusFilter == planogram.getStatus())
                .filter(planogram -> searchFilter == null
                        || planogram.getCode().toLowerCase(Locale.ROOT).contains(searchFilter)
                        || planogram.getName().toLowerCase(Locale.ROOT).contains(searchFilter))
                .map(planogram -> {

                    PlanogramConfig config =
                            configRepository
                                    .findByPlanogramIdAndOrgId(
                                            planogram.getPlanogramId(),
                                            orgId
                                    )
                                    .orElse(null);

                    return responseAssembler.buildResponse(
                            planogram,
                            config,
                            orgId
                    );
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PlanogramResponse getPlanogramById(
            String id
    ) {

        String orgId = getCurrentOrgId();

        Planogram planogram =
                planogramRepository
                        .findByPlanogramIdAndStoreOrgId(
                                id,
                                orgId
                        )
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Planogram not found"));

        storeAccessService.assertCanAccessStore(planogram.getStore());

        PlanogramConfig config =
                configRepository
                        .findByPlanogramIdAndOrgId(
                                id,
                                orgId
                        )
                        .orElse(null);

        return responseAssembler.buildResponse(
                planogram,
                config,
                orgId
        );
    }

    @Override
    @Transactional
    public PlanogramResponse updatePlanogram(
            String id,
            PlanogramRequest request
    ) {

        String orgId = getCurrentOrgId();

        Planogram planogram = planogramRepository.findByPlanogramIdAndStoreOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planogram not found"));

        // A reassignment in the request cannot bypass the current store boundary.
        storeAccessService.assertCanAccessStore(planogram.getStore());

        if (planogram.getStatus() != PlanogramStatus.DRAFT
                && planogram.getStatus() != PlanogramStatus.INACTIVE) {
            throw lifecyclePolicy.lifecycleConflict("Only DRAFT or INACTIVE Planograms can be edited");
        }

        validateRequest(request);

        if (parseStatus(request.getStatus()) != planogram.getStatus()) {
            throw lifecyclePolicy.lifecycleConflict("Use the status action to change Planogram status");
        }

        Store targetStore = validateStore(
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

        Map<String, Product> products = validateProducts(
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

        savePlanogramProducts(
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

    @Override
    @Transactional
    public PlanogramResponse duplicatePlanogram(String id, DuplicatePlanogramRequest request) {
        String orgId = getCurrentOrgId();
        Planogram source = findAccessiblePlanogram(id, orgId);
        if (request == null || isBlank(request.getCode()) || isBlank(request.getName())) {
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
        Map<String, Product> copiedProducts = validateDuplicateProducts(copiedBlocks, orgId);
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
        savePlanogramProducts(duplicate, copiedBlocks, copiedProducts, actor);

        PlanogramRequest configRequest = duplicateConfigRequest(duplicate, copiedBlocks, sourceConfig);
        PlanogramConfig duplicateConfig = configRepository.save(
                buildConfig(duplicate.getPlanogramId(), orgId, configRequest));
        return responseAssembler.buildResponse(duplicate, duplicateConfig, orgId);
    }

    @Override
    @Transactional
    public PlanogramResponse updateStatus(String id, String status) {
        String orgId = getCurrentOrgId();
        Planogram planogram = findAccessiblePlanogram(id, orgId);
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

    private Planogram findAccessiblePlanogram(String id, String orgId) {
        Planogram planogram = planogramRepository.findByPlanogramIdAndStoreOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planogram not found"));
        storeAccessService.assertCanAccessStore(planogram.getStore());
        return planogram;
    }

    private Map<String, Product> validateDuplicateProducts(List<PlanogramProductRequest> blocks, String orgId) {
        Map<String, Product> validated = new LinkedHashMap<>();
        for (PlanogramProductRequest block : blocks) {
            Product product = productRepository.findByProductIdAndOrgId(block.getProductId(), orgId)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "INVALID_PRODUCT_REFERENCE",
                            "The source Planogram contains a Product that is no longer available"));
            validated.put(product.getProductId(), product);
        }
        return validated;
    }

    private Store validateStore(
            String storeId,
            String orgId
    ) {

        Store store = storeAccessService.requireAccessibleStore(storeId, true);
        if (!orgId.equals(store.getOrgId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Store does not belong to this organization");
        }
        return store;
    }

    private Map<String, Product> validateProducts(
            List<PlanogramProductRequest> products,
            String orgId,
            Map<String, Long> permittedInactiveOccurrences
    ) {

        Map<String, Product> validated = new LinkedHashMap<>();
        Map<String, Long> usedInactiveOccurrences = new HashMap<>();
        for (PlanogramProductRequest request :
                safeList(products)) {

            Product product =
                    productRepository
                            .findByProductIdAndOrgId(
                                    request.getProductId(),
                                    orgId
                            )
                            .orElseThrow(() -> new ApiException(
                                    HttpStatus.NOT_FOUND,
                                    "PRODUCT_NOT_FOUND",
                                    "Product not found"
                            ));

            if (Boolean.FALSE.equals(
                    product.getIsActive()
            )) {
                long used = usedInactiveOccurrences.merge(product.getProductId(), 1L, Long::sum);
                long permitted = permittedInactiveOccurrences.getOrDefault(product.getProductId(), 0L);
                if (used > permitted) {
                    throw new ApiException(
                            HttpStatus.CONFLICT, "PRODUCT_INACTIVE",
                            "Inactive Product cannot be added to a Planogram: " + request.getProductId()
                    );
                }
            }
            validated.put(product.getProductId(), product);
        }
        return validated;
    }

    private void savePlanogramProducts(
            Planogram planogram,
            List<PlanogramProductRequest> requests,
            Map<String, Product> products,
            String actor
    ) {

        for (PlanogramProductRequest request :
                safeList(requests)) {

            PlanogramProduct entity =
                    new PlanogramProduct();

            entity.setPlanogramProductId(
                    UUID.randomUUID().toString()
            );

            entity.setPlanogram(planogram);
            entity.setProduct(products.get(request.getProductId()));

            entity.setExpectedQuantity(
                    request.getExpectedQuantity() != null ? request.getExpectedQuantity() : 1
            );

            entity.setExpectedRow(
                    request.getExpectedRow()
            );

            entity.setExpectedOrder(
                    request.getExpectedOrder()
            );

            entity.setExpectedPosition(
                    request.getExpectedPosition()
            );

            entity.setCreatedBy(actor);
            entity.setUpdatedBy(actor);

            planogramProductRepository.save(
                    entity
            );
        }
    }


    private String getCurrentOrgId() {
        return storeAccessService.currentOrganizationId();
    }

    private boolean isBlank(
            String value
    ) {

        return value == null ||
                value.isBlank();
    }

    private <T> List<T> safeList(
            List<T> list
    ) {

        return list == null
                ? Collections.emptyList()
                : list;
    }
}
