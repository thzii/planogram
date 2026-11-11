package com.planogram.planogrambackend.organization.controller;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.organization.dto.*;
import com.planogram.planogrambackend.organization.service.OrganizationAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrganizationAdminController {
    private final OrganizationAdminService service;

    @GetMapping("/system/organizations/page")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public PageResponse<OrganizationResponse> organizationsPage(@ModelAttribute StatusPageQuery query) {
        return service.organizationsPage(query);
    }

    @GetMapping("/system/organization-registrations/page")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public PageResponse<OrganizationRegistrationResponse> registrationsPage(@ModelAttribute StatusPageQuery query) {
        return service.registrationsPage(query);
    }

    @PostMapping("/organization-registrations")
    public ResponseEntity<OrganizationRegistrationResponse> register(
            @Valid @RequestBody OrganizationRegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(request));
    }

    @GetMapping("/system/organization-registrations")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public List<OrganizationRegistrationResponse> registrations() {
        return service.registrations();
    }

    @PostMapping("/system/organization-registrations/{id}/approve")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public OrganizationResponse approve(@PathVariable String id) {
        return service.approve(id);
    }

    @PostMapping("/system/organization-registrations/{id}/reject")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public OrganizationRegistrationResponse reject(@PathVariable String id,
                                                  @Valid @RequestBody RegistrationDecisionRequest request) {
        return service.reject(id, request);
    }

    @GetMapping("/system/organizations")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public List<OrganizationResponse> organizations() {
        return service.organizations();
    }

    @PostMapping("/system/organizations")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody OrganizationCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/system/organizations/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public OrganizationResponse update(@PathVariable String id,
                                       @Valid @RequestBody OrganizationUpdateRequest request) {
        return service.update(id, request);
    }
}
