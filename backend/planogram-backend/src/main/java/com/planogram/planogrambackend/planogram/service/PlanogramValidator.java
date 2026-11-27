package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.error.ApiException;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramProductRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.store.entity.Store;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Structural validation and normalization, independent of persistence. */
public final class PlanogramValidator {
    private PlanogramValidator() {}

    public static PlanogramStatus parseStatus(String status) {
        if (isBlank(status)) throw invalidPlanogram("Planogram status is required");
        try {
            return PlanogramStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw invalidPlanogram("Invalid Planogram status: " + status);
        }
    }

    public static void validateRequest(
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

        if (request.getCompliancePolicy() != null) {
            Set<String> positions = new HashSet<>();
            for (var block : request.getProducts()) {
                positions.add(block.getExpectedRow() + ":" + block.getExpectedOrder());
                if (block.getExpectedQuantity() == null || block.getExpectedQuantity() <= 0) {
                    throw invalidPlanogram("Every required block needs a positive expected facing count");
                }
            }
            try { request.getCompliancePolicy().validate(positions); }
            catch (IllegalArgumentException e) { throw invalidPlanogram(e.getMessage()); }
        }
        if (request.getCompetitorProducts() == null) {
            request.setCompetitorProducts(
                    new ArrayList<>()
            );
        }
    }

    private static void validateStatus(
            String status
    ) {

        parseStatus(status);
    }

    private static void validateLayout(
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

    private static void validateProductListStructure(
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

    public static void validateCompetitorProducts(
            List<String> competitorProductIds
    ) {

        Set<String> competitorIds =
                new HashSet<>();

        for (String competitorProductId :
                (competitorProductIds == null ? Collections.<String>emptyList() : competitorProductIds)) {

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

    public static ApiException invalidPlanogram(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PLANOGRAM", message);
    }
    private static boolean isBlank(
            String value
    ) {

        return value == null ||
                value.isBlank();
    }
}
