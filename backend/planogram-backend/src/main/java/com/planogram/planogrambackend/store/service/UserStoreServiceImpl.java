package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import com.planogram.planogrambackend.store.entity.UserStoreId;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.repository.UserStoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserStoreServiceImpl implements UserStoreService {

    private final UserStoreRepository userStoreRepository;
    private final UserRepository userRepository;
    private final StoreRepository storeRepository;

    @Override
    @Transactional
    public UserStore assignUserToStore(String userId, String storeId, String assignedByUserId) {
        String orgId = requireOrganization();
        User user = userRepository.findByUserIdAndOrgId(userId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("User not found in current organization"));
        Store store = storeRepository.findByStoreIdAndOrgId(storeId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found in current organization"));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new IllegalArgumentException("User is inactive");
        }
        if (!Boolean.TRUE.equals(store.getIsActive())) {
            throw new IllegalArgumentException("Store is inactive");
        }

        if (assignedByUserId != null && !assignedByUserId.isBlank()) {
            User assigningUser = userRepository.findByUserIdAndOrgId(assignedByUserId, orgId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Assigning user not found in current organization"));
            if (!Boolean.TRUE.equals(assigningUser.getIsActive())) {
                throw new IllegalArgumentException("Assigning user is inactive");
            }
        }

        UserStore assignment = userStoreRepository.findByIdUserIdAndIdStoreId(userId, storeId)
                .map(existing -> {
                    if (Boolean.TRUE.equals(existing.getIsActive())) {
                        throw new IllegalArgumentException("User is already assigned to this store");
                    }
                    return existing;
                })
                .orElseGet(UserStore::new);
        assignment.setId(new UserStoreId(userId, storeId));
        assignment.setUser(user);
        assignment.setStore(store);
        assignment.setAssignedBy(assignedByUserId);
        assignment.setIsActive(true);
        return userStoreRepository.save(assignment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Store> getActiveStoresForUser(String userId) {
        String orgId = requireOrganization();
        userRepository.findByUserIdAndOrgId(userId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("User not found in current organization"));
        return userStoreRepository.findActiveStoresForUserAndOrganization(userId, orgId);
    }

    @Override
    @Transactional
    public void removeUserFromStore(String userId, String storeId) {
        String orgId = requireOrganization();
        userRepository.findByUserIdAndOrgId(userId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("User not found in current organization"));
        storeRepository.findByStoreIdAndOrgId(storeId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found in current organization"));
        UserStore assignment = userStoreRepository.findByIdUserIdAndIdStoreId(userId, storeId)
                .filter(item -> Boolean.TRUE.equals(item.getIsActive()))
                .orElseThrow(() -> new IllegalArgumentException("Active store assignment not found"));
        assignment.setIsActive(false);
        userStoreRepository.save(assignment);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveAssignment(String userId, String storeId) {
        String orgId = requireOrganization();
        if (userRepository.findByUserIdAndOrgId(userId, orgId).isEmpty()
                || storeRepository.findByStoreIdAndOrgId(storeId, orgId).isEmpty()) {
            return false;
        }
        return userStoreRepository.existsByIdUserIdAndIdStoreIdAndIsActiveTrue(userId, storeId);
    }

    private String requireOrganization() {
        String orgId = TenantContext.getTenantId();
        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {
            throw new IllegalStateException("Organization context is required");
        }
        return orgId;
    }
}
