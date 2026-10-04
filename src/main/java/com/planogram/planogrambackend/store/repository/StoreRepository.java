package com.planogram.planogrambackend.store.repository;

import com.planogram.planogrambackend.store.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StoreRepository extends JpaRepository<Store, String> {

    Optional<Store> findByStoreId(String storeId);

    Optional<Store> findByStoreCode(String storeCode);

    boolean existsByStoreCode(String storeCode);
}