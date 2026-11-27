package com.planogram.planogrambackend.planogram.service;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.planogram.document.PlanogramConfig;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.repository.PlanogramConfigRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramSpecifications;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import static com.planogram.planogrambackend.planogram.service.PlanogramValidator.*;
import static com.planogram.planogrambackend.planogram.service.PlanogramConfigMapper.*;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class PlanogramQueries {
    private final PlanogramRepository planogramRepository;
    private final PlanogramConfigRepository configRepository;
    private final PlanogramResponseAssembler responseAssembler;
    private final StoreAccessService storeAccessService;
    private final PlanogramResources resources;

    public PageResponse<PlanogramResponse> getPlanogramsPage(PlanogramPageQuery query) {
        query.validate();
        String orgId = resources.getCurrentOrgId();
        List<String> allowedStores = storeAccessService.hasOrganizationWideAccess()
                ? null : storeAccessService.getAccessibleStoreIds();
        if (!query.getStoreId().isEmpty()) storeAccessService.requireVisibleStore(query.getStoreId());
        return PageResponse.from(planogramRepository.findAll(
                PlanogramSpecifications.matching(query, orgId, allowedStores),
                query.toPageable("planogramId", "name")).map(planogram -> responseAssembler.buildResponse(planogram,
                        configRepository.findByPlanogramIdAndOrgId(planogram.getPlanogramId(), orgId).orElse(null), orgId)));
    }

    public List<PlanogramResponse> getAllPlanograms() {

        return getPlanograms(null, null, null);
    }

    public List<PlanogramResponse> getPlanograms(String storeId, String status, String search) {

        String orgId = resources.getCurrentOrgId();

        List<String> accessibleStoreIds = storeAccessService.getAccessibleStoreIds();
        if (!resources.isBlank(storeId) && !accessibleStoreIds.contains(storeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed");
        }
        PlanogramStatus statusFilter = resources.isBlank(status) ? null : parseStatus(status);
        String searchFilter = resources.isBlank(search) ? null : search.trim().toLowerCase(Locale.ROOT);
        return planogramRepository
                .findAllByStoreStoreIdIn(accessibleStoreIds)
                .stream()
                .filter(planogram -> resources.isBlank(storeId) || storeId.equals(planogram.getStoreId()))
                .filter(planogram -> statusFilter == null || statusFilter == planogram.getStatus())
                .filter(planogram -> searchFilter == null
                        || planogram.getCode().toLowerCase(Locale.ROOT).contains(searchFilter)
                        || planogram.getName().toLowerCase(Locale.ROOT).contains(searchFilter))
                .map(planogram -> {

                    PlanogramConfig config =
                            configRepository
                                    .findByPlanogramIdAndOrgId(
                                            planogram.getPlanogramId(),
                                            orgId
                                    )
                                    .orElse(null);

                    return responseAssembler.buildResponse(
                            planogram,
                            config,
                            orgId
                    );
                })
                .collect(Collectors.toList());
    }

    public PlanogramResponse getPlanogramById(
            String id
    ) {

        String orgId = resources.getCurrentOrgId();

        Planogram planogram =
                planogramRepository
                        .findByPlanogramIdAndStoreOrgId(
                                id,
                                orgId
                        )
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Planogram not found"));

        storeAccessService.assertCanAccessStore(planogram.getStore());

        PlanogramConfig config =
                configRepository
                        .findByPlanogramIdAndOrgId(
                                id,
                                orgId
                        )
                        .orElse(null);

        return responseAssembler.buildResponse(
                planogram,
                config,
                orgId
        );
    }
}
