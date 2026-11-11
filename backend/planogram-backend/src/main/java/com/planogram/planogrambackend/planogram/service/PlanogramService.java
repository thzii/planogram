package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;

import java.util.List;

public interface PlanogramService {

    PageResponse<PlanogramResponse> getPlanogramsPage(PlanogramPageQuery query);

    PlanogramResponse createPlanogram(
            PlanogramRequest request
    );

    List<PlanogramResponse> getAllPlanograms();

    List<PlanogramResponse> getPlanograms(String storeId, String status, String search);

    PlanogramResponse getPlanogramById(
            String id
    );

    PlanogramResponse updatePlanogram(
            String id,
            PlanogramRequest request
    );

    PlanogramResponse duplicatePlanogram(String id, DuplicatePlanogramRequest request);

    PlanogramResponse updateStatus(String id, String status);
}
