package com.planogram.planogrambackend.planogram.controller;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.planogram.dto.request.DuplicatePlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramPageQuery;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.request.PlanogramStatusRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/planograms")
@RequiredArgsConstructor
public class PlanogramController {

    private final PlanogramService planogramService;

    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<PageResponse<PlanogramResponse>> getPlanogramsPage(@ModelAttribute PlanogramPageQuery query) {
        return ResponseEntity.ok(planogramService.getPlanogramsPage(query));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    public ResponseEntity<PlanogramResponse> createPlanogram(
            @RequestBody PlanogramRequest request
    ) {

        return ResponseEntity.ok(
                planogramService.createPlanogram(request)
        );
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<List<PlanogramResponse>> getAllPlanograms(
            @RequestParam(required = false) String storeId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search) {

        return ResponseEntity.ok(
                planogramService.getPlanograms(storeId, status, search)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<PlanogramResponse> getPlanogramById(
            @PathVariable String id
    ) {

        return ResponseEntity.ok(
                planogramService.getPlanogramById(id)
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    public ResponseEntity<PlanogramResponse> updatePlanogram(
            @PathVariable String id,
            @RequestBody PlanogramRequest request
    ) {

        return ResponseEntity.ok(
                planogramService.updatePlanogram(
                        id,
                        request
                )
        );
    }

    @PostMapping("/{id}/duplicate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PlanogramResponse> duplicatePlanogram(
            @PathVariable String id,
            @RequestBody DuplicatePlanogramRequest request) {
        return ResponseEntity.ok(planogramService.duplicatePlanogram(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PlanogramResponse> updateStatus(
            @PathVariable String id,
            @RequestBody PlanogramStatusRequest request) {
        return ResponseEntity.ok(planogramService.updateStatus(id,
                request != null ? request.getStatus() : null));
    }
}
