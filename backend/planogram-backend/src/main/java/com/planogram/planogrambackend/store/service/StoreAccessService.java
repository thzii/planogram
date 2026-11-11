package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.AiWorkerAuthenticationToken;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.repository.UserStoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StoreAccessService {

    private static final Set<UserRole> ASSIGNMENT_SCOPED_ROLES = Set.of(
            UserRole.FIELD_AGENT,
            UserRole.SALES_MANAGER
    );

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final UserStoreRepository userStoreRepository;

    public List<Store> getAccessibleActiveStores() {
        AccessContext context = currentContext();
        if (isOrganizationWide(context.role())) {
            return storeRepository.findAllByOrgIdAndIsActiveTrue(context.orgId());
        }
        requireAssignmentScopedRole(context.role());
        return userStoreRepository.findActiveStoresForUserAndOrganization(
                context.user().getUserId(), context.orgId());
    }

    /**
     * Returns stores visible in management/read APIs. Organization administrators can
     * manage inactive stores, while assignment-scoped users continue to see active
     * assignments only.
     */
    public List<Store> getVisibleStores() {
        AccessContext context = currentContext();
        if (isOrganizationWide(context.role())) {
            return storeRepository.findAllByOrgId(context.orgId());
        }
        requireAssignmentScopedRole(context.role());
        return userStoreRepository.findActiveStoresForUserAndOrganization(
                context.user().getUserId(), context.orgId());
    }

    public List<String> getAccessibleStoreIds() {
        AccessContext context = currentContext();
        if (isOrganizationWide(context.role())) {
            return storeRepository.findAllByOrgId(context.orgId()).stream()
                    .map(Store::getStoreId)
                    .toList();
        }
        requireAssignmentScopedRole(context.role());
        return userStoreRepository.findActiveStoresForUserAndOrganization(
                        context.user().getUserId(), context.orgId()).stream()
                .map(Store::getStoreId)
                .toList();
    }

    public Store requireAccessibleStore(String storeId, boolean requireActive) {
        AccessContext context = currentContext();
        Store store = storeRepository.findByStoreIdAndOrgId(storeId, context.orgId())
                .orElseThrow(this::accessDenied);
        assertCanAccessStore(context, store);
        if (requireActive && !Boolean.TRUE.equals(store.getIsActive())) {
            throw accessDenied();
        }
        return store;
    }

    public Store requireVisibleStore(String storeId) {
        AccessContext context = currentContext();
        Store store = storeRepository.findByStoreIdAndOrgId(storeId, context.orgId())
                .orElseThrow(this::accessDenied);
        assertCanAccessStore(context, store);
        if (!isOrganizationWide(context.role()) && !Boolean.TRUE.equals(store.getIsActive())) {
            throw accessDenied();
        }
        return store;
    }

    public void assertCanAccessStore(Store store) {
        assertCanAccessStore(currentContext(), store);
    }

    public boolean hasOrganizationWideAccess() {
        return isOrganizationWide(currentContext().role());
    }

    public String currentOrganizationId() {
        return currentContext().orgId();
    }

    public String currentUserId() {
        AccessContext context = currentContext();
        if (context.user() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Worker authentication has no application user");
        }
        return context.user().getUserId();
    }

    private void assertCanAccessStore(AccessContext context, Store store) {
        if (store == null || store.getOrgId() == null || !context.orgId().equals(store.getOrgId())) {
            throw accessDenied();
        }
        if (isOrganizationWide(context.role())) {
            return;
        }
        requireAssignmentScopedRole(context.role());
        if (!userStoreRepository.existsByIdUserIdAndIdStoreIdAndIsActiveTrue(
                context.user().getUserId(), store.getStoreId())) {
            throw accessDenied();
        }
    }

    private AccessContext currentContext() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        String orgId = TenantContext.getTenantId();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Authenticated organization is required");
        }
        if (authentication instanceof AiWorkerAuthenticationToken) {
            return new AccessContext(orgId, UserRole.SYSTEM_ADMIN, null);
        }
        UserRole role = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .map(this::parseRole)
                .findFirst()
                .orElseThrow(this::accessDenied);
        User user = userRepository.findByUsernameAndOrgId(authentication.getName(), orgId)
                .filter(candidate -> Boolean.TRUE.equals(candidate.getIsActive()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user is not active in this organization"));
        return new AccessContext(orgId, role, user);
    }

    private UserRole parseRole(String value) {
        try {
            return UserRole.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw accessDenied();
        }
    }

    private boolean isOrganizationWide(UserRole role) {
        return role == UserRole.ADMIN || role == UserRole.SYSTEM_ADMIN;
    }

    private void requireAssignmentScopedRole(UserRole role) {
        if (!ASSIGNMENT_SCOPED_ROLES.contains(role)) {
            throw accessDenied();
        }
    }

    private ResponseStatusException accessDenied() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Store access is not allowed");
    }

    private record AccessContext(String orgId, UserRole role, User user) {
    }
}
