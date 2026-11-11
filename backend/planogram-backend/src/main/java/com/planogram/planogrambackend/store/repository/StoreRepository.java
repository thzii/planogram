package com.planogram.planogrambackend.store.repository;

import com.planogram.planogrambackend.store.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StoreRepository extends JpaRepository<Store, String>, JpaSpecificationExecutor<Store> {

    List<Store> findAllByOrgId(String orgId);

    List<Store> findAllByOrgIdAndIsActiveTrue(String orgId);

    Optional<Store> findByStoreIdAndOrgId(String storeId, String orgId);

    boolean existsByStoreCodeAndOrgId(String storeCode, String orgId);

    boolean existsByStoreCodeAndOrgIdAndStoreIdNot(
            String storeCode, String orgId, String storeId);
}
