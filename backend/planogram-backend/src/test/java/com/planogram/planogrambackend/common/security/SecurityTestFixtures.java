package com.planogram.planogrambackend.common.security;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class SecurityTestFixtures {
    private SecurityTestFixtures() {
    }

    public static UserRepository userRepository() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findByUsernameBypassTenant(anyString())).thenAnswer(invocation -> {
            String username = invocation.getArgument(0);
            String roleName = username.startsWith("fixture-")
                    ? username.substring("fixture-".length())
                    : username;
            UserRole role = UserRole.valueOf(roleName);
            User user = new User();
            user.setUserId("user-" + username);
            user.setUsername(username);
            user.setRole(role.name());
            user.setOrgId(role == UserRole.SYSTEM_ADMIN ? null : "org-a");
            user.setIsActive(true);
            return Optional.of(user);
        });
        return repository;
    }
}
