package com.planogram.planogrambackend.competitor.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.competitor.dto.request.CompetitorProductRequest;
import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;
import com.planogram.planogrambackend.competitor.entity.CompetitorProduct;
import com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProduct;
import com.planogram.planogrambackend.competitor.entity.OrganizationCompetitorProductId;
import com.planogram.planogrambackend.competitor.mapper.CompetitorProductMapper;
import com.planogram.planogrambackend.competitor.repository.CompetitorProductRepository;
import com.planogram.planogrambackend.competitor.repository.OrganizationCompetitorProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompetitorProductServiceImpl
        implements CompetitorProductService {

    private final CompetitorProductRepository competitorProductRepository;

    private final OrganizationCompetitorProductRepository
            organizationCompetitorProductRepository;

    private final CompetitorProductMapper competitorProductMapper;

    // ============================================================
    // CREATE GLOBAL COMPETITOR
    // SYSTEM_ADMIN
    // ============================================================

    @Override
    public CompetitorProductResponse createCompetitorProduct(
            CompetitorProductRequest request
    ) {

        validateRequest(request);

        String skuCode = request.getSkuCode().trim();

        if (competitorProductRepository.existsBySkuCode(skuCode)) {

            throw new RuntimeException(
                    "Competitor SKU already exists: " + skuCode
            );
        }

        CompetitorProduct competitorProduct =
                competitorProductMapper.toEntity(request);

        competitorProduct.setCompetitorProductId(
                UUID.randomUUID().toString()
        );

        competitorProduct.setSkuCode(skuCode);

        competitorProduct.setItemCode(
                trimToNull(request.getItemCode())
        );

        competitorProduct.setBrandName(
                request.getBrandName().trim()
        );

        competitorProduct.setCategoryName(
                trimToNull(request.getCategoryName())
        );

        competitorProduct.setSubCategoryName(
                trimToNull(request.getSubCategoryName())
        );

        competitorProduct.setProductName(
                request.getProductName().trim()
        );

        competitorProduct.setReferenceImageUrl(
                trimToNull(request.getReferenceImageUrl())
        );

        if (competitorProduct.getIsActive() == null) {
            competitorProduct.setIsActive(true);
        }

        LocalDateTime now = LocalDateTime.now();

        competitorProduct.setCreatedAt(now);
        competitorProduct.setUpdatedAt(now);

        CompetitorProduct saved =
                competitorProductRepository.save(
                        competitorProduct
                );

        return buildResponse(saved, null);
    }

    // ============================================================
    // GET ALL
    // ============================================================

    @Override
    public List<CompetitorProductResponse> getAllCompetitorProducts() {

        String orgId = TenantContext.getTenantId();

        return competitorProductRepository
                .findAllByIsActiveTrueOrderByBrandNameAscProductNameAsc()
                .stream()
                .map(product -> {

                    boolean assigned =
                            orgId != null &&
                                    organizationCompetitorProductRepository
                                            .existsByIdOrgIdAndIdCompetitorProductIdAndIsActiveTrue(
                                                    orgId,
                                                    product.getCompetitorProductId()
                                            );

                    return buildResponse(
                            product,
                            assigned
                    );
                })
                .collect(Collectors.toList());
    }

    // ============================================================
    // GET BY ID
    // ============================================================

    @Override
    public CompetitorProductResponse getCompetitorProductById(
            String id
    ) {

        CompetitorProduct product =
                competitorProductRepository
                        .findByCompetitorProductId(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Competitor product not found"
                                )
                        );

        String orgId = TenantContext.getTenantId();

        boolean assigned =
                orgId != null &&
                        organizationCompetitorProductRepository
                                .existsByIdOrgIdAndIdCompetitorProductIdAndIsActiveTrue(
                                        orgId,
                                        id
                                );

        return buildResponse(
                product,
                assigned
        );
    }

    // ============================================================
    // UPDATE GLOBAL COMPETITOR
    // SYSTEM_ADMIN
    // ============================================================

    @Override
    public CompetitorProductResponse updateCompetitorProduct(
            String id,
            CompetitorProductRequest request
    ) {

        validateRequest(request);

        CompetitorProduct product =
                competitorProductRepository
                        .findByCompetitorProductId(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Competitor product not found"
                                )
                        );

        String skuCode = request.getSkuCode().trim();

        if (competitorProductRepository
                .existsBySkuCodeAndCompetitorProductIdNot(
                        skuCode,
                        id
                )) {

            throw new RuntimeException(
                    "Competitor SKU already exists: " + skuCode
            );
        }

        competitorProductMapper.updateEntityFromRequest(
                request,
                product
        );

        product.setSkuCode(skuCode);

        product.setItemCode(
                trimToNull(request.getItemCode())
        );

        product.setBrandName(
                request.getBrandName().trim()
        );

        product.setCategoryName(
                trimToNull(request.getCategoryName())
        );

        product.setSubCategoryName(
                trimToNull(request.getSubCategoryName())
        );

        product.setProductName(
                request.getProductName().trim()
        );

        product.setReferenceImageUrl(
                trimToNull(request.getReferenceImageUrl())
        );

        product.setUpdatedAt(
                LocalDateTime.now()
        );

        CompetitorProduct updated =
                competitorProductRepository.save(product);

        String orgId = TenantContext.getTenantId();

        boolean assigned =
                orgId != null &&
                        organizationCompetitorProductRepository
                                .existsByIdOrgIdAndIdCompetitorProductIdAndIsActiveTrue(
                                        orgId,
                                        id
                                );

        return buildResponse(
                updated,
                assigned
        );
    }

    // ============================================================
    // DEACTIVATE GLOBAL COMPETITOR
    // SYSTEM_ADMIN
    // ============================================================

    @Override
    public void deleteCompetitorProduct(
            String id
    ) {

        CompetitorProduct product =
                competitorProductRepository
                        .findByCompetitorProductId(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Competitor product not found"
                                )
                        );

        /*
         * Soft delete.
         * Không xóa vật lý vì competitor có thể
         * đã được sử dụng trong Planogram / Analysis.
         */
        product.setIsActive(false);

        product.setUpdatedAt(
                LocalDateTime.now()
        );

        competitorProductRepository.save(product);
    }

    // ============================================================
    // ASSIGN TO CURRENT ORGANIZATION
    // ADMIN
    // ============================================================

    @Override
    public CompetitorProductResponse assignToOrganization(
            String id
    ) {

        String orgId = getRequiredOrgId();

        CompetitorProduct competitorProduct =
                competitorProductRepository
                        .findByCompetitorProductId(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Competitor product not found"
                                )
                        );

        if (!Boolean.TRUE.equals(
                competitorProduct.getIsActive()
        )) {

            throw new RuntimeException(
                    "Cannot assign inactive competitor product"
            );
        }

        OrganizationCompetitorProductId mappingId =
                new OrganizationCompetitorProductId(
                        orgId,
                        id
                );

        OrganizationCompetitorProduct mapping =
                organizationCompetitorProductRepository
                        .findById(mappingId)
                        .orElse(null);

        LocalDateTime now = LocalDateTime.now();

        if (mapping == null) {

            mapping = new OrganizationCompetitorProduct();

            mapping.setId(mappingId);
            mapping.setIsActive(true);
            mapping.setCreatedAt(now);
            mapping.setUpdatedAt(now);

        } else {

            if (Boolean.TRUE.equals(
                    mapping.getIsActive()
            )) {

                throw new RuntimeException(
                        "Competitor product is already assigned"
                );
            }

            mapping.setIsActive(true);
            mapping.setUpdatedAt(now);
        }

        organizationCompetitorProductRepository.save(mapping);

        return buildResponse(
                competitorProduct,
                true
        );
    }

    // ============================================================
    // REMOVE FROM CURRENT ORGANIZATION
    // ADMIN
    // ============================================================

    @Override
    public void removeFromOrganization(
            String id
    ) {

        String orgId = getRequiredOrgId();

        OrganizationCompetitorProduct mapping =
                organizationCompetitorProductRepository
                        .findByIdOrgIdAndIdCompetitorProductId(
                                orgId,
                                id
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Competitor product is not assigned to this organization"
                                )
                        );

        mapping.setIsActive(false);

        mapping.setUpdatedAt(
                LocalDateTime.now()
        );

        organizationCompetitorProductRepository.save(mapping);
    }

    // ============================================================
    // VALIDATION
    // ============================================================

    private void validateRequest(
            CompetitorProductRequest request
    ) {

        if (request == null) {
            throw new RuntimeException(
                    "Competitor product request is required"
            );
        }

        if (request.getSkuCode() == null ||
                request.getSkuCode().trim().isEmpty()) {

            throw new RuntimeException(
                    "SKU code is required"
            );
        }

        if (request.getBrandName() == null ||
                request.getBrandName().trim().isEmpty()) {

            throw new RuntimeException(
                    "Brand name is required"
            );
        }

        if (request.getProductName() == null ||
                request.getProductName().trim().isEmpty()) {

            throw new RuntimeException(
                    "Product name is required"
            );
        }
    }

    // ============================================================
    // TENANT
    // ============================================================

    private String getRequiredOrgId() {

        String orgId = TenantContext.getTenantId();

        if (orgId == null ||
                orgId.trim().isEmpty()) {

            throw new RuntimeException(
                    "Organization context is required"
            );
        }

        return orgId;
    }

    // ============================================================
    // STRING
    // ============================================================

    private String trimToNull(String value) {

        if (value == null) {
            return null;
        }

        String trimmed = value.trim();

        return trimmed.isEmpty()
                ? null
                : trimmed;
    }

    // ============================================================
    // RESPONSE
    // ============================================================

    private CompetitorProductResponse buildResponse(
            CompetitorProduct product,
            Boolean assignedToOrganization
    ) {

        CompetitorProductResponse response =
                competitorProductMapper.toResponse(product);

        response.setAssignedToOrganization(
                assignedToOrganization
        );

        return response;
    }
}