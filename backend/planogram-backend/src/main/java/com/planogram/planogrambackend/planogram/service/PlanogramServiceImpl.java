package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.mapper.PlanogramMapper;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import static com.planogram.planogrambackend.planogram.service.PlanogramValidator.*;
import static com.planogram.planogrambackend.planogram.service.PlanogramConfigMapper.*;
import org.springframework.stereotype.Service;

@Service
public class PlanogramServiceImpl implements PlanogramService {
    private final PlanogramQueries queries;
    private final PlanogramCommands commands;
    private final PlanogramDuplicator duplicator;

    public PlanogramServiceImpl(PlanogramRepository planogramRepository, PlanogramProductRepository planogramProductRepository, PlanogramConfigRepository configRepository, PlanogramMapper planogramMapper, ProductRepository productRepository, PlanogramResponseAssembler responseAssembler, StoreAccessService storeAccessService, PlanogramLifecyclePolicy lifecyclePolicy) {
        PlanogramResources resources = new PlanogramResources(planogramRepository, planogramProductRepository, productRepository, storeAccessService);
        this.queries = new PlanogramQueries(planogramRepository, configRepository, responseAssembler, storeAccessService, resources);
        this.commands = new PlanogramCommands(planogramRepository, planogramProductRepository, configRepository, planogramMapper, responseAssembler, storeAccessService, lifecyclePolicy, resources);
        this.duplicator = new PlanogramDuplicator(planogramRepository, planogramProductRepository, configRepository, responseAssembler, storeAccessService, resources);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlanogramResponse> getPlanogramsPage(PlanogramPageQuery query) {
        return queries.getPlanogramsPage(query);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanogramResponse> getAllPlanograms() {
        return queries.getAllPlanograms();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanogramResponse> getPlanograms(String storeId, String status, String search) {
        return queries.getPlanograms(storeId, status, search);
    }

    @Override
    @Transactional(readOnly = true)
    public PlanogramResponse getPlanogramById(
            String id
    ) {
        return queries.getPlanogramById(id);
    }

    @Override
    @Transactional
    public PlanogramResponse createPlanogram(
            PlanogramRequest request
    ) {
        return commands.createPlanogram(request);
    }

    @Override
    @Transactional
    public PlanogramResponse updatePlanogram(
            String id,
            PlanogramRequest request
    ) {
        return commands.updatePlanogram(id, request);
    }

    @Override
    @Transactional
    public PlanogramResponse updateStatus(String id, String status) {
        return commands.updateStatus(id, status);
    }

    @Override
    @Transactional
    public PlanogramResponse duplicatePlanogram(String id, DuplicatePlanogramRequest request) {
        return duplicator.duplicatePlanogram(id, request);
    }
}
