package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;

@RequiredArgsConstructor
final class InspectionAccess {
    private final AnalysisSessionRepository sessionRepository;
    private final PlanogramService planogramService;
    private final StoreRepository storeRepository;

    void requireInspectionReadRole() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        boolean allowedRole = authentication.getAuthorities().stream().anyMatch(authority ->
                "ROLE_ADMIN".equals(authority.getAuthority())
                        || "ROLE_FIELD_AGENT".equals(authority.getAuthority())
                        || "ROLE_SALES_MANAGER".equals(authority.getAuthority()));
        if (!allowedRole) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Inspection read is not authorized");
        }
    }

    void validateFrozenInputOrLegacyResources(AnalysisSession session) {
        if (session.getInspectionSnapshot() != null) {
            validateSnapshotIdentity(session);
            return;
        }
        var context = session.getContext();
        var planogram = planogramService.getPlanogramById(context.getPlanogramId());
        if (!java.util.Objects.equals(planogram.getStoreId(), context.getStoreId())
                || !isActiveStoreInOrganization(context.getStoreId(), context.getOrgId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Inspection resource is not assigned to this organization");
        }
    }

    void validateSnapshotIdentity(AnalysisSession session) {
        var context = session.getContext();
        var snapshot = session.getInspectionSnapshot();
        if (snapshot == null || !"inspection-snapshot-v1".equals(snapshot.getSnapshotVersion())
                || !java.util.Objects.equals(context.getStoreId(), snapshot.getStoreId())
                || !java.util.Objects.equals(context.getPlanogramId(), snapshot.getPlanogramId())
                || snapshot.getCapturedAt() == null || snapshot.getProducts() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inspection snapshot is invalid");
        }
    }

    AnalysisSession findSessionInCurrentOrganization(String sessionId) {
        return sessionRepository.findBySessionIdAndContextOrgId(sessionId, currentOrgId())
                .orElseThrow(this::inspectionNotFound);
    }

    ResponseStatusException inspectionNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Inspection session not found");
    }

    boolean isActiveStoreInOrganization(String storeId, String orgId) {
        return storeRepository.findByStoreIdAndOrgId(storeId, orgId)
                .map(store -> Boolean.TRUE.equals(store.getIsActive()))
                .orElse(false);
    }

    String currentOrgId() {
        String orgId = TenantContext.getTenantId();
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)
                || authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated organization is required");
        }
        return orgId;
    }
}
