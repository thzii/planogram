package com.planogram.planogrambackend.auth;

import com.planogram.planogrambackend.auth.dto.request.CreateUserRequest;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.mapper.UserMapper;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.service.UserServiceImpl;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserAuthorizationServiceTest {
    private UserRepository users;
    private UserServiceImpl service;

    @BeforeEach
    void setup() {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, List.of()));
        users = mock(UserRepository.class);
        service = new UserServiceImpl(users, Mappers.getMapper(UserMapper.class), mock(PasswordEncoder.class),
                mock(com.planogram.planogrambackend.auth.repository.UserSessionRepository.class));
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void organizationAdminCannotCreateSystemAdmin() {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("attacker");
        request.setEmail("attacker@example.test");
        request.setPassword("password");
        request.setFullName("Attacker");
        request.setRole("SYSTEM_ADMIN");
        request.setIsActive(true);

        assertThrows(RuntimeException.class, () -> service.createUser(request));
        verify(users, never()).save(any());
    }

    @Test
    void foreignUserIdCannotBeReadThroughOrganizationAdminService() {
        assertThrows(RuntimeException.class, () -> service.getUserById("org-b-user"));
        verify(users).findByUserIdAndOrgId("org-b-user", "org-a");
        verify(users, never()).findById(any());
    }

    @Test
    void systemAdminWithNullableOrganizationCanReadOwnIdentity() {
        User systemAdmin = new User();
        systemAdmin.setUserId("system-user");
        systemAdmin.setUsername("system");
        systemAdmin.setRole("SYSTEM_ADMIN");
        systemAdmin.setOrgId(null);
        systemAdmin.setIsActive(true);
        when(users.findByUsernameBypassTenant("system")).thenReturn(Optional.of(systemAdmin));
        TenantContext.clear();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("system", null, List.of()));

        assertNull(service.getCurrentUser().getOrgId());
    }
}
