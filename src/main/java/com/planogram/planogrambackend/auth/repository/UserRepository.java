package com.planogram.planogrambackend.auth.repository;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.common.repository.BaseJpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends BaseJpaRepository<User, String> {


    @Query(
            value = "SELECT * FROM `USER` WHERE Username = :username",
            nativeQuery = true
    )
    Optional<User> findByUsernameBypassTenant(
            @Param("username") String username
    );

    @Query(
            value = "SELECT * FROM `USER` WHERE RefreshToken = :refreshToken",
            nativeQuery = true
    )
    Optional<User> findByRefreshTokenBypassTenant(
            @Param("refreshToken") String refreshToken
    );



    List<User> findAllByOrgId(String orgId);

    Optional<User> findByUserIdAndOrgId(
            String userId,
            String orgId
    );

    Optional<User> findByUsernameAndOrgId(
            String username,
            String orgId
    );


    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByEmailAndUserIdNot(
            String email,
            String userId
    );
}