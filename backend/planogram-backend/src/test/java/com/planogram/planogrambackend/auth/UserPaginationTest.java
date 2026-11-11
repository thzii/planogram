package com.planogram.planogrambackend.auth;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSpecifications;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
class UserPaginationTest {
    @Autowired EntityManager entities;
    @Autowired UserRepository users;

    @Test
    void userSearchAndCountsExcludeOtherTenantsAndSystemAdministrators() {
        persist("active", "org-a", true);
        persist("inactive", "org-a", false);
        persist("foreign", "org-b", true);
        persist("system", null, true);
        StatusPageQuery query = new StatusPageQuery(); query.setSearch("example.test"); query.setStatus("ACTIVE");
        query.validate();
        var result = users.findAll(UserSpecifications.matching(query, "org-a"), query.toPageable("userId", "fullName"));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(User::getUserId).containsExactly("active");
    }

    private void persist(String id, String orgId, boolean active) {
        User user = new User(); user.setUserId(id); user.setOrgId(orgId); user.setUsername(id);
        user.setFullName("Agent " + id); user.setEmail(id + "@example.test"); user.setPasswordHash("fixture");
        user.setRole(orgId == null ? "SYSTEM_ADMIN" : "FIELD_AGENT"); user.setIsActive(active);
        entities.persist(user);
    }
}
