package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.planogram.dto.response.CompetitorReferenceResponse;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramLayoutResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramProductResponse;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.mapper.ProductReferenceImageResponseMapper;
import com.planogram.planogrambackend.product.repository.ProductRepository;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PlanogramResponseAssembler {
    private final PlanogramMapper planogramMapper;
    private final PlanogramProductRepository planogramProductRepository;
    private final ProductRepository productRepository;
    private final ProductReferenceImageResponseMapper referenceImageResponseMapper;

    public PlanogramResponse buildResponse(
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

            response.setCompliancePolicy(new com.planogram.planogrambackend.planogram.document.CompliancePolicy());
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

        response.setCompliancePolicy(com.planogram.planogrambackend.planogram.document.CompliancePolicy.copyOf(config.getCompliancePolicy()));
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

    private List<CompetitorReferenceResponse>
    toCompetitorResponses(
            List<String> competitorProductIds
    ) {

        return safeList(competitorProductIds)
                .stream()
                .filter(id -> !isBlank(id))
                .distinct()
                .map(id -> {
                    CompetitorReferenceResponse response = new CompetitorReferenceResponse();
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
