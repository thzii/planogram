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
            value = "SELECT * FROM `user` WHERE Username = :username",
            nativeQuery = true
    )
    Optional<User> findByUsernameBypassTenant(
            @Param("username") String username
    );

    /**
     * Temporary fail-closed compatibility hook. The canonical user table has no
     * refresh-token column; P0-005 replaces this with user_session lookup.
     */
    default Optional<User> findByRefreshTokenBypassTenant(String refreshToken) {
        return Optional.empty();
    }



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
