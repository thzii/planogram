package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.planogram.planogrambackend.planogram.service.PlanogramValidator.*;
import static com.planogram.planogrambackend.planogram.service.PlanogramConfigMapper.*;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class PlanogramResources {
    private final PlanogramRepository planogramRepository;
    private final PlanogramProductRepository planogramProductRepository;
    private final ProductRepository productRepository;
    private final StoreAccessService storeAccessService;

    Planogram findAccessiblePlanogram(String id, String orgId) {
        Planogram planogram = planogramRepository.findByPlanogramIdAndStoreOrgId(id, orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Planogram not found"));
        storeAccessService.assertCanAccessStore(planogram.getStore());
        return planogram;
    }

    Map<String, Product> validateDuplicateProducts(List<PlanogramProductRequest> blocks, String orgId) {
        Map<String, Product> validated = new LinkedHashMap<>();
        for (PlanogramProductRequest block : blocks) {
            Product product = productRepository.findByProductIdAndOrgId(block.getProductId(), orgId)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "INVALID_PRODUCT_REFERENCE",
                            "The source Planogram contains a Product that is no longer available"));
            validated.put(product.getProductId(), product);
        }
        return validated;
    }

    Store validateStore(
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

    void validatePolicyReferences(PlanogramRequest request, String orgId) {
        if (request.getCompliancePolicy() == null) return;
        for (String productId : request.getCompliancePolicy().getAllowedProductIds()) {
            Product product = productRepository.findByProductIdAndOrgId(productId, orgId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found"));
            if (!Boolean.TRUE.equals(product.getIsActive())) {
                throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_INACTIVE", "Permitted additional products must be active");
            }
        }
    }

    Map<String, Product> validateProducts(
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

    void savePlanogramProducts(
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

    String getCurrentOrgId() {
        return storeAccessService.currentOrganizationId();
    }

    boolean isBlank(
            String value
    ) {

        return value == null ||
                value.isBlank();
    }

    <T> List<T> safeList(
            List<T> list
    ) {

        return list == null
                ? Collections.emptyList()
                : list;
    }
}
