package com.planogram.planogrambackend.planogram.controller;

import com.planogram.planogrambackend.planogram.dto.request.PlanogramRequest;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/planograms")
@RequiredArgsConstructor
public class PlanogramController {

    private final PlanogramService planogramService;

    @PostMapping
    public ResponseEntity<PlanogramResponse> createPlanogram(
            @RequestBody PlanogramRequest request
    ) {

        return ResponseEntity.ok(
                planogramService.createPlanogram(request)
        );
    }

    @GetMapping
    public ResponseEntity<List<PlanogramResponse>> getAllPlanograms() {

        return ResponseEntity.ok(
                planogramService.getAllPlanograms()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlanogramResponse> getPlanogramById(
            @PathVariable String id
    ) {

        return ResponseEntity.ok(
                planogramService.getPlanogramById(id)
        );
    }

    @PutMapping("/{id}")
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
}