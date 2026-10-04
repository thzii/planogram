package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;

import java.util.List;

public interface PlanogramService {

    PlanogramResponse createPlanogram(
            PlanogramRequest request
    );

    List<PlanogramResponse> getAllPlanograms();

    PlanogramResponse getPlanogramById(
            String id
    );

    PlanogramResponse updatePlanogram(
            String id,
            PlanogramRequest request
    );
}