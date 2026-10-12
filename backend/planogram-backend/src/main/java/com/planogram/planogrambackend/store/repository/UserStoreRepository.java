package com.planogram.planogrambackend.store.repository;

import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import com.planogram.planogrambackend.store.entity.UserStoreId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserStoreRepository extends JpaRepository<UserStore, UserStoreId> {

    Optional<UserStore> findByIdUserIdAndIdStoreId(String userId, String storeId);

    List<UserStore> findAllByIdUserIdAndIsActiveTrue(String userId);

    boolean existsByIdUserIdAndIdStoreIdAndIsActiveTrue(String userId, String storeId);

    @Query("""
            select assignment.store
            from UserStore assignment
            where assignment.id.userId = :userId
              and assignment.isActive = true
              and assignment.store.orgId = :orgId
              and assignment.store.isActive = true
            """)
    List<Store> findActiveStoresForUserAndOrganization(
            @Param("userId") String userId,
            @Param("orgId") String orgId
    );
}
