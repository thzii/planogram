package com.planogram.planogrambackend.auth;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.service.AuthServiceImpl;
import com.planogram.planogrambackend.common.security.CustomUserDetailsService;
import com.planogram.planogrambackend.common.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** No application context or live persistence; real password provider and JWT signing. */
class AuthLifecycleTest {
    private UserRepository users;
    private User user;
    private JwtUtil jwt;
    private AuthServiceImpl service;
    private MockHttpServletResponse response;

    @BeforeEach void setup() {
        users = mock(UserRepository.class);
        user = new User();user.setUsername("fixture-worker");user.setOrgId("org-a");user.setRole("FIELD_AGENT");
        user.setIsActive(true);user.setRefreshToken("fixture-refresh");
        user.setRefreshTokenExpiry(LocalDateTime.now().plusDays(1));
        var encoder = new BCryptPasswordEncoder();
        user.setPasswordHash(encoder.encode("fixture-password"));
        when(users.findByUsernameBypassTenant("fixture-worker")).thenReturn(Optional.of(user));
        when(users.findByRefreshTokenBypassTenant(anyString())).thenAnswer(call ->
                call.getArgument(0).equals(user.getRefreshToken()) ? Optional.of(user) : Optional.empty());
        jwt = spy(new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 86400000));
        var provider = new DaoAuthenticationProvider(new CustomUserDetailsService(users));
        provider.setPasswordEncoder(encoder);
        AuthenticationManager manager = provider::authenticate;
        service = new AuthServiceImpl(manager, jwt, users);
        response = new MockHttpServletResponse();
    }

    private void denied(String token) {
        assertEquals(401, assertThrows(ResponseStatusException.class,
                () -> service.refreshToken(token, response)).getStatusCode().value());
        verify(jwt, never()).generateToken(any(), any(), any());
    }

    @Test void activeUserRefreshUsesCurrentRoleAndOrganizationAndRotates() {
        user.setRole("SALES_MANAGER");user.setOrgId("org-new");
        var result = service.refreshToken("fixture-refresh", response);
        assertEquals("SALES_MANAGER", jwt.extractRole(result.getAccessToken()));
        assertEquals("org-new", jwt.extractOrgId(result.getAccessToken()));
        assertNotEquals("fixture-refresh", user.getRefreshToken());
        assertTrue(user.getRefreshTokenExpiry().isAfter(LocalDateTime.now().plusDays(6)));
        assertTrue(response.getHeader("Set-Cookie").contains("HttpOnly"));
        assertTrue(response.getHeader("Set-Cookie").contains("Path=/api/auth"));
        verify(users).save(user);
    }

    @Test void disabledUserWithStillValidRefreshIsRejectedAndRevoked() {
        user.setIsActive(false);denied("fixture-refresh");
        assertNull(user.getRefreshToken());assertNull(user.getRefreshTokenExpiry());
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"));verify(users).save(user);
    }

    @Test void missingActiveStatusFailsClosed() {
        user.setIsActive(null);denied("fixture-refresh");assertNull(user.getRefreshToken());
    }

    @Test void deletedUserOrInvalidTokenCannotRefresh() {
        when(users.findByRefreshTokenBypassTenant("fixture-refresh")).thenReturn(Optional.empty());
        denied("fixture-refresh");verify(users, never()).save(any());
    }

    @Test void missingAndBlankRefreshTokensAreRejectedBeforeLookup() {
        denied(null);denied(" ");verify(users, never()).findByRefreshTokenBypassTenant(any());
    }

    @Test void expiredRefreshIsRevokedWithoutIssuingJwt() {
        user.setRefreshTokenExpiry(LocalDateTime.now().minusSeconds(1));denied("fixture-refresh");
        assertNull(user.getRefreshToken());assertNull(user.getRefreshTokenExpiry());
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"));
    }

    @Test void missingRefreshExpiryIsRejected() {
        user.setRefreshTokenExpiry(null);denied("fixture-refresh");assertNull(user.getRefreshToken());
    }

    @Test void rotatedTokenCannotBeReusedButReplacementWorks() {
        service.refreshToken("fixture-refresh", response);String replacement = user.getRefreshToken();
        clearInvocations(jwt);denied("fixture-refresh");
        assertNotNull(service.refreshToken(replacement, response).getAccessToken());
    }

    @Test void logoutRevokesOnlyMatchingRefreshAndClearsCookie() {
        service.logout("fixture-refresh", response);
        assertNull(user.getRefreshToken());assertNull(user.getRefreshTokenExpiry());
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"));denied("fixture-refresh");
    }

    @Test void unrelatedLogoutDoesNotRevokeActiveUsers() {
        service.logout("unrelated", response);assertEquals("fixture-refresh", user.getRefreshToken());
        verify(users, never()).save(any());
    }

    @Test void activeLoginAuthenticatesPasswordAndIssuesExistingCookie() {
        var result = service.login(new LoginRequest("fixture-worker", "fixture-password"), response);
        assertEquals("fixture-worker", jwt.extractUsername(result.getAccessToken()));
        assertNotNull(user.getLastLoginAt());assertNotEquals("fixture-refresh", user.getRefreshToken());
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=604800"));
    }

    @Test void disabledLoginAndWrongPasswordIssueNoTokens() {
        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("fixture-worker", "wrong"), response));
        user.setIsActive(false);
        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("fixture-worker", "fixture-password"), response));
        verify(jwt, never()).generateToken(any(), any(), any());verify(users, never()).save(any());
    }
}
