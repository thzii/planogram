package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;
import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.document.PlanogramLayout;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramLayoutResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramProductResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlanogramServiceImpl implements PlanogramService {

    private final PlanogramRepository planogramRepository;

    private final PlanogramProductRepository planogramProductRepository;

    private final PlanogramConfigRepository configRepository;

    private final PlanogramMapper planogramMapper;

    private final ProductRepository productRepository;

    private final ProductReferenceImageResponseMapper referenceImageResponseMapper;

    private final StoreAccessService storeAccessService;

    @Override
    @Transactional
    public PlanogramResponse createPlanogram(
            PlanogramRequest request
    ) {

        String orgId = getCurrentOrgId();

        validateRequest(request);

        if (parseStatus(request.getStatus()) != PlanogramStatus.DRAFT) {
            throw lifecycleConflict("New Planograms must start in DRAFT status");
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

        return buildResponse(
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

                    return buildResponse(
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

        return buildResponse(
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
            throw lifecycleConflict("Only DRAFT or INACTIVE Planograms can be edited");
        }

        validateRequest(request);

        if (parseStatus(request.getStatus()) != planogram.getStatus()) {
            throw lifecycleConflict("Use the status action to change Planogram status");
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

        return buildResponse(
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
        return buildResponse(duplicate, duplicateConfig, orgId);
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
            return buildResponse(planogram, config, orgId);
        }
        if (!allowedTransition(current, target)) {
            throw lifecycleConflict("Planogram cannot transition from " + current + " to " + target);
        }
        if (target == PlanogramStatus.ACTIVE) {
            validateActivation(planogram, orgId);
        }
        if (target == PlanogramStatus.EXPIRED
                && (planogram.getValidTo() == null || planogram.getValidTo().isAfter(LocalDate.now()))) {
            throw lifecycleConflict("Planogram can be marked EXPIRED only after ValidTo");
        }
        planogram.setStatus(target);
        planogram.setUpdatedBy(storeAccessService.currentUserId());
        Planogram saved = planogramRepository.save(planogram);
        PlanogramConfig config = configRepository.findByPlanogramIdAndOrgId(id, orgId).orElse(null);
        return buildResponse(saved, config, orgId);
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

    private PlanogramRequest duplicateConfigRequest(Planogram duplicate,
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
        request.setCompetitorProducts(sourceConfig != null ? sourceConfig.getCompetitorProducts() : List.of());
        request.setKpiRules(sourceConfig != null ? sourceConfig.getKpiRules() : Map.of());
        request.setTargetMetrics(sourceConfig != null ? sourceConfig.getTargetMetrics() : Map.of());
        return request;
    }

    private boolean allowedTransition(PlanogramStatus current, PlanogramStatus target) {
        return switch (current) {
            case DRAFT -> target == PlanogramStatus.ACTIVE || target == PlanogramStatus.INACTIVE;
            case ACTIVE -> target == PlanogramStatus.INACTIVE || target == PlanogramStatus.EXPIRED;
            case INACTIVE -> target == PlanogramStatus.DRAFT || target == PlanogramStatus.ACTIVE;
            case EXPIRED -> target == PlanogramStatus.DRAFT;
        };
    }

    private void validateActivation(Planogram planogram, String orgId) {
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
            Product product = productRepository.findByProductIdAndOrgId(block.getProductId(), orgId)
                    .orElseThrow(() -> lifecycleConflict("Planogram contains an unavailable Product"));
            if (!Boolean.TRUE.equals(product.getIsActive())) {
                throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_INACTIVE",
                        "All Products must be active before Planogram activation");
            }
        }
    }

    private ApiException lifecycleConflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_PLANOGRAM_STATUS_TRANSITION", message);
    }

    private PlanogramStatus parseStatus(String status) {
        if (isBlank(status)) throw invalidPlanogram("Planogram status is required");
        try {
            return PlanogramStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw invalidPlanogram("Invalid Planogram status: " + status);
        }
    }

    private void validateRequest(
            PlanogramRequest request
    ) {

        if (request == null) {
            throw invalidPlanogram("Planogram request cannot be null");
        }

        if (isBlank(request.getStoreId())) {
            throw invalidPlanogram("Store ID is required");
        }

        if (isBlank(request.getCode())) {
            throw invalidPlanogram("Planogram code is required");
        }

        if (isBlank(request.getName())) {
            throw invalidPlanogram("Planogram name is required");
        }

        if (isBlank(request.getStatus())) {
            throw invalidPlanogram("Planogram status is required");
        }

        validateStatus(
                request.getStatus()
        );

        if (request.getValidFrom() == null) {
            throw invalidPlanogram("ValidFrom is required");
        }

        if (request.getValidTo() != null &&
                request.getValidFrom()
                        .isAfter(request.getValidTo())) {

            throw invalidPlanogram("ValidFrom cannot be after ValidTo");
        }

        validateLayout(request);

        if (request.getProducts() == null) {
            request.setProducts(
                    new ArrayList<>()
            );
        }

        validateProductListStructure(
                request.getProducts(),
                request.getLayout()
        );

        if (request.getCompetitorProducts() == null) {
            request.setCompetitorProducts(
                    new ArrayList<>()
            );
        }
    }

    private void validateStatus(
            String status
    ) {

        parseStatus(status);
    }

    private void validateLayout(
            PlanogramRequest request
    ) {

        if (request.getLayout() == null) {
            throw invalidPlanogram("Planogram layout is required");
        }

        Integer rows =
                request.getLayout().getRows();

        Integer columns =
                request.getLayout().getColumns();

        if (rows == null || rows <= 0) {
            throw invalidPlanogram("Layout rows must be greater than 0");
        }

        if (columns == null || columns <= 0) {
            throw invalidPlanogram("Layout columns must be greater than 0");
        }

        if (rows > 100 || columns > 100) {
            throw invalidPlanogram("Layout cannot exceed 100 rows or 100 columns");
        }
    }

    private void validateProductListStructure(
            List<PlanogramProductRequest> products,
            com.planogram.planogrambackend.planogram.dto.request.PlanogramLayoutRequest layout
    ) {

        Set<String> occupiedBlocks =
                new HashSet<>();

        for (PlanogramProductRequest product :
                products) {

            if (product == null) {
                throw invalidPlanogram("Planogram product cannot be null");
            }

            if (isBlank(product.getProductId())) {
                throw invalidPlanogram("Product ID is required");
            }

            if (product.getExpectedQuantity() != null &&
                    product.getExpectedQuantity() < 0) {

                throw invalidPlanogram("Expected quantity cannot be negative");
            }

            if (product.getExpectedRow() == null || product.getExpectedRow() <= 0) {

                throw invalidPlanogram("Expected row must be greater than 0");
            }

            if (product.getExpectedOrder() == null || product.getExpectedOrder() <= 0) {

                throw invalidPlanogram("Expected order must be greater than 0");
            }

            if (product.getExpectedRow() > layout.getRows()
                    || product.getExpectedOrder() > layout.getColumns()) {
                throw invalidPlanogram("Product block is outside the declared layout");
            }

            String block = product.getExpectedRow() + ":" + product.getExpectedOrder();
            if (!occupiedBlocks.add(block)) {
                throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_BLOCK_POSITION",
                        "Duplicate planogram block at row/order " + block);
            }
        }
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

    private void validateCompetitorProducts(
            List<String> competitorProductIds
    ) {

        Set<String> competitorIds =
                new HashSet<>();

        for (String competitorProductId :
                safeList(competitorProductIds)) {

            if (isBlank(competitorProductId)) {

                throw invalidPlanogram("Competitor product ID cannot be blank");
            }

            if (!competitorIds.add(
                    competitorProductId
            )) {

                throw invalidPlanogram("Duplicate competitor product in planogram: " + competitorProductId);
            }

        }
    }

    private ApiException invalidPlanogram(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PLANOGRAM", message);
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

    private PlanogramConfig buildConfig(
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

    private void updateConfig(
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

    private PlanogramResponse buildResponse(
            Planogram planogram,
            PlanogramConfig config,
            String orgId
    ) {

        PlanogramResponse response =
                planogramMapper.toResponse(
                        planogram,
                        config
                );

        List<PlanogramProduct> planogramProducts =
                planogramProductRepository
                        .findAllByPlanogramPlanogramIdOrderByExpectedRowAscExpectedOrderAscCreatedAtAsc(
                                planogram.getPlanogramId()
                        );

        Map<String, Product> productMap =
                loadProducts(
                        planogramProducts,
                        orgId
                );

        response.setProducts(
                planogramProducts
                        .stream()
                        .map(product ->
                                toPlanogramProductResponse(
                                        product,
                                        productMap.get(
                                                product.getProductId()
                                        )
                                )
                        )
                        .filter(
                                responseProduct ->
                                        responseProduct != null
                        )
                        .collect(Collectors.toList())
        );

        if (config == null) {

            response.setLayout(null);

            response.setCompetitorProducts(
                    Collections.emptyList()
            );

            response.setKpiRules(
                    Collections.emptyMap()
            );

            response.setTargetMetrics(
                    Collections.emptyMap()
            );

            return response;
        }

        if (config.getLayout() != null) {

            PlanogramLayoutResponse layoutResponse =
                    new PlanogramLayoutResponse();

            layoutResponse.setRows(
                    config.getLayout().getRows()
            );

            layoutResponse.setColumns(
                    config.getLayout().getColumns()
            );

            response.setLayout(layoutResponse);

        } else {

            response.setLayout(null);
        }

        response.setCompetitorProducts(
                toCompetitorResponses(
                        config.getCompetitorProducts()
                )
        );

        response.setKpiRules(
                config.getKpiRules() != null
                        ? config.getKpiRules()
                        : Collections.emptyMap()
        );

        response.setTargetMetrics(
                config.getTargetMetrics() != null
                        ? config.getTargetMetrics()
                        : Collections.emptyMap()
        );

        return response;
    }

    /**
     * Load only organization-owned products.
     */
    private Map<String, Product> loadProducts(
            List<PlanogramProduct> planogramProducts,
            String orgId
    ) {

        Set<String> productIds =
                new HashSet<>();

        safeList(planogramProducts)
                .forEach(product ->
                        productIds.add(
                                product.getProductId()
                        )
                );

        if (productIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, Product> result =
                new LinkedHashMap<>();

        for (String productId :
                productIds) {

            productRepository
                    .findByProductIdAndOrgId(
                            productId,
                            orgId
                    )
                    .ifPresent(
                            product ->
                                    result.put(
                                            productId,
                                            product
                                    )
                    );
        }

        return result;
    }

    private List<CompetitorProductResponse>
    toCompetitorResponses(
            List<String> competitorProductIds
    ) {

        return safeList(competitorProductIds)
                .stream()
                .filter(id -> !isBlank(id))
                .distinct()
                .map(id -> {
                    CompetitorProductResponse response = new CompetitorProductResponse();
                    response.setCompetitorProductId(id);
                    return response;
                })
                .collect(Collectors.toList());
    }

    private PlanogramProductResponse
    toPlanogramProductResponse(
            PlanogramProduct planogramProduct,
            Product product
    ) {

        if (product == null) {
            return null;
        }

        PlanogramProductResponse response =
                toBasicProductResponse(product);

        response.setPlanogramProductId(
                planogramProduct.getPlanogramProductId()
        );

        response.setExpectedQuantity(
                planogramProduct.getExpectedQuantity()
        );

        response.setExpectedRow(
                planogramProduct.getExpectedRow()
        );

        response.setExpectedOrder(
                planogramProduct.getExpectedOrder()
        );

        response.setExpectedPosition(
                planogramProduct.getExpectedPosition()
        );

        return response;
    }

    private PlanogramProductResponse
    toBasicProductResponse(
            Product product
    ) {

        PlanogramProductResponse response =
                new PlanogramProductResponse();

        response.setProductId(
                product.getProductId()
        );

        response.setSkuCode(
                product.getSkuCode()
        );

        response.setProductName(
                product.getProductName()
        );

        if (product.getBrand() != null) {

            response.setBrandId(
                    product.getBrand()
                            .getBrandId()
            );

            response.setBrandName(
                    product.getBrand()
                            .getBrandName()
            );
        }

        if (product.getCategory() != null) {

            response.setCategoryId(
                    product.getCategory()
                            .getCategoryId()
            );

            response.setCategoryName(
                    product.getCategory()
                            .getCategoryName()
            );
        }

        response.setReferenceImageUrl(
                referenceImageResponseMapper.primaryUrl(product)
        );

        response.setReferenceImages(referenceImageResponseMapper.toResponses(product));

        response.setIsActive(
                product.getIsActive()
        );

        return response;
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
