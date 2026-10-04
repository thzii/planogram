package com.planogram.planogrambackend.store.controller;

import com.planogram.planogrambackend.store.dto.request.OrganizationStoreRequest;
import com.planogram.planogrambackend.store.dto.response.OrganizationStoreResponse;
import com.planogram.planogrambackend.store.service.OrganizationStoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organization-stores")
@RequiredArgsConstructor
public class OrganizationStoreController {

    private final OrganizationStoreService organizationStoreService;


    @PostMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<OrganizationStoreResponse>
    assignStoreToOrganization(
            @RequestBody OrganizationStoreRequest request
    ) {

        return ResponseEntity.ok(
                organizationStoreService
                        .assignStoreToOrganization(request)
        );
    }

    @GetMapping("/{orgId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<List<OrganizationStoreResponse>>
    getOrganizationStores(
            @PathVariable String orgId
    ) {

        return ResponseEntity.ok(
                organizationStoreService
                        .getOrganizationStores(orgId)
        );
    }


    @GetMapping("/{orgId}/{storeId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<OrganizationStoreResponse>
    getOrganizationStore(
            @PathVariable String orgId,
            @PathVariable String storeId
    ) {

        return ResponseEntity.ok(
                organizationStoreService
                        .getOrganizationStore(
                                orgId,
                                storeId
                        )
        );
    }


    @DeleteMapping("/{orgId}/{storeId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<Void> removeStoreFromOrganization(
            @PathVariable String orgId,
            @PathVariable String storeId
    ) {

        organizationStoreService.removeStoreFromOrganization(
                orgId,
                storeId
        );

        return ResponseEntity.noContent().build();
    }
}