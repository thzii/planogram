package com.planogram.planogrambackend.store.repository;

import com.planogram.planogrambackend.store.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface StoreRepository extends JpaRepository<Store, String> {

    List<Store> findAllByOrgId(String orgId);

    List<Store> findAllByOrgIdAndIsActiveTrue(String orgId);

    Optional<Store> findByStoreIdAndOrgId(String storeId, String orgId);

    boolean existsByStoreCodeAndOrgId(String storeCode, String orgId);

    boolean existsByStoreCodeAndOrgIdAndStoreIdNot(
            String storeCode, String orgId, String storeId);
}
