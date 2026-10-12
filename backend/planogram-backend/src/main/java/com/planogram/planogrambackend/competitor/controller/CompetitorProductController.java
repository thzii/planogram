package com.planogram.planogrambackend.competitor.controller;

import com.planogram.planogrambackend.competitor.dto.request.CompetitorProductRequest;
import com.planogram.planogrambackend.competitor.dto.response.CompetitorProductResponse;
import com.planogram.planogrambackend.competitor.service.CompetitorProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/competitor-products")
@RequiredArgsConstructor
public class CompetitorProductController {

    private final CompetitorProductService competitorProductService;

    // ============================================================
    // SYSTEM ADMIN - GLOBAL MASTER
    // ============================================================

    @PostMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<CompetitorProductResponse>
    createCompetitorProduct(
            @RequestBody CompetitorProductRequest request
    ) {

        return ResponseEntity.ok(
                competitorProductService
                        .createCompetitorProduct(request)
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<CompetitorProductResponse>
    updateCompetitorProduct(
            @PathVariable String id,
            @RequestBody CompetitorProductRequest request
    ) {

        return ResponseEntity.ok(
                competitorProductService
                        .updateCompetitorProduct(
                                id,
                                request
                        )
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<Void>
    deleteCompetitorProduct(
            @PathVariable String id
    ) {

        competitorProductService
                .deleteCompetitorProduct(id);

        return ResponseEntity.noContent().build();
    }

    // ============================================================
    // VIEW
    // ============================================================

    @GetMapping
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<List<CompetitorProductResponse>>
    getAllCompetitorProducts() {

        return ResponseEntity.ok(
                competitorProductService
                        .getAllCompetitorProducts()
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<CompetitorProductResponse>
    getCompetitorProductById(
            @PathVariable String id
    ) {

        return ResponseEntity.ok(
                competitorProductService
                        .getCompetitorProductById(id)
        );
    }

    // ============================================================
    // ORGANIZATION ADMIN
    // ============================================================

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CompetitorProductResponse>
    assignToOrganization(
            @PathVariable String id
    ) {

        return ResponseEntity.ok(
                competitorProductService
                        .assignToOrganization(id)
        );
    }

    @DeleteMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void>
    removeFromOrganization(
            @PathVariable String id
    ) {

        competitorProductService
                .removeFromOrganization(id);

        return ResponseEntity.noContent().build();
    }
}