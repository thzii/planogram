package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.competitor.entity.CompetitorProduct;
import com.planogram.planogrambackend.competitor.repository.CompetitorProductRepository;
import com.planogram.planogrambackend.competitor.repository.OrganizationCompetitorProductRepository;
import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.document.PlanogramLayout;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramLayoutResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramProductResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.repository.OrganizationStoreRepository;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.entity.Store;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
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

    private final CompetitorProductRepository competitorProductRepository;

    private final OrganizationCompetitorProductRepository organizationCompetitorProductRepository;

    private final UserRepository userRepository;

    private final OrganizationStoreRepository organizationStoreRepository;
    private final StoreRepository storeRepository;

    @Override
    @Transactional
    public PlanogramResponse createPlanogram(
            PlanogramRequest request
    ) {

        String orgId = requireAdminOrganization();

        validateRequest(request);

        validateStore(
                request.getStoreId(),
                orgId
        );

        validateProducts(
                request.getProducts(),
                orgId
        );

        validateCompetitorProducts(
                request.getCompetitorProducts(),
                orgId
        );

        if (planogramRepository.existsByCodeAndOrgId(
                request.getCode(),
                orgId
        )) {

            throw new RuntimeException(
                    "Planogram code already exists: "
                            + request.getCode()
            );
        }

        String planogramId =
                UUID.randomUUID().toString();

        Planogram planogram =
                planogramMapper.toEntity(request);

        planogram.setPlanogramId(planogramId);
        planogram.setOrgId(orgId);
        planogram.setCreatedBy(getCurrentUserId());

        Planogram savedPlanogram =
                planogramRepository.save(planogram);

        savePlanogramProducts(
                planogramId,
                request.getProducts()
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

        String orgId = getCurrentOrgId();

        return planogramRepository
                .findAllByOrgId(orgId)
                .stream()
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
                        .findByPlanogramIdAndOrgId(
                                id,
                                orgId
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Khong tim thay Planogram"
                                )
                        );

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

        String orgId = requireAdminOrganization();

        Planogram planogram = planogramRepository.findByPlanogramIdAndOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planogram not found"));

        // A reassignment in the request cannot bypass the current store boundary.
        validateStore(planogram.getStoreId(), orgId);

        validateRequest(request);

        validateStore(
                request.getStoreId(),
                orgId
        );

        validateProducts(
                request.getProducts(),
                orgId
        );

        validateCompetitorProducts(
                request.getCompetitorProducts(),
                orgId
        );

        boolean codeUsed =
                planogramRepository
                        .existsByCodeAndOrgIdAndPlanogramIdNot(
                                request.getCode(),
                                orgId,
                                id
                        );

        if (codeUsed) {

            throw new RuntimeException(
                    "Planogram code already exists: "
                            + request.getCode()
            );
        }

        planogramMapper.updateEntityFromRequest(
                request,
                planogram
        );

        planogram.setPlanogramId(id);
        planogram.setOrgId(orgId);

        Planogram updatedPlanogram =
                planogramRepository.save(planogram);

        planogramProductRepository
                .deleteAllByPlanogramId(id);

        savePlanogramProducts(
                id,
                request.getProducts()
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

    private void validateRequest(
            PlanogramRequest request
    ) {

        if (request == null) {
            throw new RuntimeException(
                    "Planogram request cannot be null"
            );
        }

        if (isBlank(request.getStoreId())) {
            throw new RuntimeException(
                    "Store ID is required"
            );
        }

        if (isBlank(request.getCode())) {
            throw new RuntimeException(
                    "Planogram code is required"
            );
        }

        if (isBlank(request.getName())) {
            throw new RuntimeException(
                    "Planogram name is required"
            );
        }

        if (isBlank(request.getStatus())) {
            throw new RuntimeException(
                    "Planogram status is required"
            );
        }

        validateStatus(
                request.getStatus()
        );

        if (request.getValidFrom() != null &&
                request.getValidTo() != null &&
                request.getValidFrom()
                        .isAfter(request.getValidTo())) {

            throw new RuntimeException(
                    "ValidFrom cannot be after ValidTo"
            );
        }

        validateLayout(request);

        if (request.getProducts() == null) {
            request.setProducts(
                    new ArrayList<>()
            );
        }

        validateProductListStructure(
                request.getProducts()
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

        Set<String> allowedStatuses =
                Set.of(
                        "DRAFT",
                        "ACTIVE",
                        "INACTIVE",
                        "EXPIRED"
                );

        if (!allowedStatuses.contains(
                status.toUpperCase()
        )) {

            throw new RuntimeException(
                    "Invalid Planogram status: "
                            + status
            );
        }
    }

    private void validateLayout(
            PlanogramRequest request
    ) {

        if (request.getLayout() == null) {
            throw new RuntimeException(
                    "Planogram layout is required"
            );
        }

        Integer rows =
                request.getLayout().getRows();

        Integer columns =
                request.getLayout().getColumns();

        if (rows == null || rows <= 0) {
            throw new RuntimeException(
                    "Layout rows must be greater than 0"
            );
        }

        if (columns == null || columns <= 0) {
            throw new RuntimeException(
                    "Layout columns must be greater than 0"
            );
        }

        if (rows > 100 || columns > 100) {
            throw new RuntimeException(
                    "Layout cannot exceed 100 rows or 100 columns"
            );
        }
    }

    private void validateProductListStructure(
            List<PlanogramProductRequest> products
    ) {

        Set<String> productIds =
                new HashSet<>();

        for (PlanogramProductRequest product :
                products) {

            if (product == null) {
                throw new RuntimeException(
                        "Planogram product cannot be null"
                );
            }

            if (isBlank(product.getProductId())) {
                throw new RuntimeException(
                        "Product ID is required"
                );
            }

            if (!productIds.add(
                    product.getProductId()
            )) {

                throw new RuntimeException(
                        "Duplicate product in planogram: "
                                + product.getProductId()
                );
            }

            if (product.getExpectedQuantity() != null &&
                    product.getExpectedQuantity() < 0) {

                throw new RuntimeException(
                        "Expected quantity cannot be negative"
                );
            }

            if (product.getExpectedRow() != null &&
                    product.getExpectedRow() <= 0) {

                throw new RuntimeException(
                        "Expected row must be greater than 0"
                );
            }

            if (product.getExpectedOrder() != null &&
                    product.getExpectedOrder() <= 0) {

                throw new RuntimeException(
                        "Expected order must be greater than 0"
                );
            }
        }
    }

    private void validateStore(
            String storeId,
            String orgId
    ) {

        if (!organizationStoreRepository
                .existsByOrgIdAndStoreIdAndIsActiveTrue(
                        orgId,
                        storeId
                )) {

            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Store is not assigned to this organization");
        }
        Store store = storeRepository.findByStoreId(storeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store not found"));
        if (!Boolean.TRUE.equals(store.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Store is inactive");
        }
    }

    private void validateProducts(
            List<PlanogramProductRequest> products,
            String orgId
    ) {

        for (PlanogramProductRequest request :
                safeList(products)) {

            Product product =
                    productRepository
                            .findByProductIdAndOrgId(
                                    request.getProductId(),
                                    orgId
                            )
                            .orElseThrow(() ->
                                    new RuntimeException(
                                            "Product not found: "
                                                    + request.getProductId()
                                    )
                            );

            if (Boolean.FALSE.equals(
                    product.getIsActive()
            )) {

                throw new RuntimeException(
                        "Product is inactive: "
                                + request.getProductId()
                );
            }
        }
    }

    /**
     * Validate that every competitor selected in the Planogram:
     *
     * 1. Exists in the global competitor master.
     * 2. Is active globally.
     * 3. Is assigned and active for the current organization.
     * 4. Does not appear more than once.
     */
    private void validateCompetitorProducts(
            List<String> competitorProductIds,
            String orgId
    ) {

        Set<String> competitorIds =
                new HashSet<>();

        for (String competitorProductId :
                safeList(competitorProductIds)) {

            if (isBlank(competitorProductId)) {

                throw new RuntimeException(
                        "Competitor product ID cannot be blank"
                );
            }

            if (!competitorIds.add(
                    competitorProductId
            )) {

                throw new RuntimeException(
                        "Duplicate competitor product in planogram: "
                                + competitorProductId
                );
            }

            CompetitorProduct competitorProduct =
                    competitorProductRepository
                            .findByCompetitorProductId(
                                    competitorProductId
                            )
                            .orElseThrow(() ->
                                    new RuntimeException(
                                            "Competitor product not found: "
                                                    + competitorProductId
                                    )
                            );

            if (Boolean.FALSE.equals(
                    competitorProduct.getIsActive()
            )) {

                throw new RuntimeException(
                        "Competitor product is inactive: "
                                + competitorProductId
                );
            }

            boolean assigned =
                    organizationCompetitorProductRepository
                            .existsByIdOrgIdAndIdCompetitorProductIdAndIsActiveTrue(
                                    orgId,
                                    competitorProductId
                            );

            if (!assigned) {

                throw new RuntimeException(
                        "Competitor product is not assigned to this organization: "
                                + competitorProductId
                );
            }
        }
    }

    private void savePlanogramProducts(
            String planogramId,
            List<PlanogramProductRequest> requests
    ) {

        for (PlanogramProductRequest request :
                safeList(requests)) {

            PlanogramProduct entity =
                    new PlanogramProduct();

            entity.setPlanogramProductId(
                    UUID.randomUUID().toString()
            );

            entity.setPlanogramId(
                    planogramId
            );

            entity.setProductId(
                    request.getProductId()
            );

            entity.setExpectedQuantity(
                    request.getExpectedQuantity()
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
                        .findAllByPlanogramId(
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

    /**
     * Load competitor products from the global competitor master.
     *
     * Competitor products do NOT belong to the organization,
     * therefore they must NOT be loaded through ProductRepository
     * or filtered by OrgID.
     */
    private List<CompetitorProductResponse>
    toCompetitorResponses(
            List<String> competitorProductIds
    ) {

        return safeList(competitorProductIds)
                .stream()
                .map(competitorProductRepository::findByCompetitorProductId)
                .filter(java.util.Optional::isPresent)
                .map(java.util.Optional::get)
                .map(this::toCompetitorProductResponse)
                .collect(Collectors.toList());
    }

    private CompetitorProductResponse
    toCompetitorProductResponse(
            CompetitorProduct competitorProduct
    ) {

        CompetitorProductResponse response =
                new CompetitorProductResponse();

        response.setCompetitorProductId(
                competitorProduct.getCompetitorProductId()
        );

        response.setSkuCode(
                competitorProduct.getSkuCode()
        );

        response.setItemCode(
                competitorProduct.getItemCode()
        );

        response.setBrandName(
                competitorProduct.getBrandName()
        );

        response.setCategoryName(
                competitorProduct.getCategoryName()
        );

        response.setSubCategoryName(
                competitorProduct.getSubCategoryName()
        );

        response.setProductName(
                competitorProduct.getProductName()
        );

        response.setReferenceImageUrl(
                competitorProduct.getReferenceImageUrl()
        );

        response.setIsActive(
                competitorProduct.getIsActive()
        );

        return response;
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

        response.setItemCode(
                product.getItemCode()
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

        if (product.getSubCategory() != null) {

            response.setSubCategoryId(
                    product.getSubCategory()
                            .getSubCategoryId()
            );

            response.setSubCategoryName(
                    product.getSubCategory()
                            .getSubCategoryName()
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

    private String requireAdminOrganization() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        if (authentication.getAuthorities().stream().noneMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Planogram mutation requires ADMIN");
        }
        String orgId = TenantContext.getTenantId();
        if (isBlank(orgId) || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated organization is required");
        }
        return orgId;
    }

    private String getCurrentOrgId() {

        String orgId =
                TenantContext.getTenantId();

        if (orgId == null ||
                orgId.isBlank()) {

            throw new RuntimeException(
                    "Tenant context is missing"
            );
        }

        return orgId;
    }

    private String getCurrentUserId() {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        if (authentication == null ||
                authentication.getName() == null ||
                authentication.getName().isBlank()) {

            throw new RuntimeException(
                    "Authenticated user is missing"
            );
        }

        String username =
                authentication.getName();

        String orgId =
                getCurrentOrgId();

        User user =
                userRepository
                        .findByUsernameAndOrgId(
                                username,
                                orgId
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Authenticated user not found: "
                                                + username
                                )
                        );

        if (Boolean.FALSE.equals(
                user.getIsActive()
        )) {

            throw new RuntimeException(
                    "Authenticated user is inactive: "
                            + username
            );
        }

        return user.getUserId();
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
