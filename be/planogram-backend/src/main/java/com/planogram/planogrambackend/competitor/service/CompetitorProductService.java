package com.planogram.planogrambackend.competitor.service;

import com.planogram.planogrambackend.competitor.dto.request.CompetitorProductRequest;
import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;

import java.util.List;

public interface CompetitorProductService {

    CompetitorProductResponse createCompetitorProduct(
            CompetitorProductRequest request
    );

    List<CompetitorProductResponse> getAllCompetitorProducts();

    CompetitorProductResponse getCompetitorProductById(
            String id
    );

    CompetitorProductResponse updateCompetitorProduct(
            String id,
            CompetitorProductRequest request
    );

    void deleteCompetitorProduct(
            String id
    );

    CompetitorProductResponse assignToOrganization(
            String id
    );

    void removeFromOrganization(
            String id
    );
}