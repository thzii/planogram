package com.planogram.planogrambackend.store.repository;

import com.planogram.planogrambackend.store.entity.OrganizationStore;
import com.planogram.planogrambackend.store.entity.OrganizationStoreId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationStoreRepository
        extends JpaRepository<OrganizationStore, OrganizationStoreId> {

    List<OrganizationStore> findAllByOrgId(String orgId);

    List<OrganizationStore> findAllByOrgIdAndIsActiveTrue(String orgId);

    Optional<OrganizationStore> findByOrgIdAndStoreId(
            String orgId,
            String storeId
    );

    Optional<OrganizationStore> findByOrgIdAndStoreIdAndIsActiveTrue(
            String orgId,
            String storeId
    );

    boolean existsByOrgIdAndStoreId(
            String orgId,
            String storeId
    );

    boolean existsByOrgIdAndStoreIdAndIsActiveTrue(
            String orgId,
            String storeId
    );
}