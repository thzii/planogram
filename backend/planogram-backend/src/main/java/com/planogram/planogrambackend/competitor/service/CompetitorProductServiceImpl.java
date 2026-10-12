package com.planogram.planogrambackend.competitor.service;

import com.planogram.planogrambackend.competitor.dto.request.CompetitorProductRequest;
import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Keeps legacy CRUD routes explicit while competitor IDs live in PlanogramConfig. */
@Service
@Deprecated(forRemoval = true)
public class CompetitorProductServiceImpl implements CompetitorProductService {

    @Override
    public CompetitorProductResponse createCompetitorProduct(CompetitorProductRequest request) {
        throw removed();
    }

    @Override
    public List<CompetitorProductResponse> getAllCompetitorProducts() {
        throw removed();
    }

    @Override
    public CompetitorProductResponse getCompetitorProductById(String id) {
        throw removed();
    }

    @Override
    public CompetitorProductResponse updateCompetitorProduct(String id, CompetitorProductRequest request) {
        throw removed();
    }

    @Override
    public void deleteCompetitorProduct(String id) {
        throw removed();
    }

    @Override
    public CompetitorProductResponse assignToOrganization(String id) {
        throw removed();
    }

    @Override
    public void removeFromOrganization(String id) {
        throw removed();
    }

    private ResponseStatusException removed() {
        return new ResponseStatusException(HttpStatus.GONE,
                "Relational competitor CRUD is retired; Planogram competitor IDs are Mongo metadata");
    }
}
