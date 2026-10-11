package com.planogram.planogrambackend.auth;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import com.planogram.planogrambackend.auth.service.AuthServiceImpl;
import com.planogram.planogrambackend.auth.service.RefreshTokenCodec;
import com.planogram.planogrambackend.common.security.CustomUserDetailsService;
import com.planogram.planogrambackend.common.security.JwtUtil;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Unit coverage only; database locking and transaction concurrency require MariaDB integration tests. */
class AuthLifecycleTest {
    private static final String RAW_REFRESH_TOKEN = "fixture-refresh";

    private UserRepository users;
    private UserSessionRepository sessions;
    private OrganizationRepository organizations;
    private User user;
    private UserSession session;
    private RefreshTokenCodec codec;
    private JwtUtil jwt;
    private AuthServiceImpl service;
    private MockHttpServletResponse response;

    @BeforeEach
    void setup() {
        users = mock(UserRepository.class);
        sessions = mock(UserSessionRepository.class);
        organizations = mock(OrganizationRepository.class);
        codec = new RefreshTokenCodec();

        user = tenantUser("user-a", "fixture-worker", "org-a");
        var encoder = new BCryptPasswordEncoder();
        user.setPasswordHash(encoder.encode("fixture-password"));
        when(users.findByUsernameBypassTenant("fixture-worker")).thenReturn(Optional.of(user));

        Organization organization = new Organization();
        organization.setOrgId("org-a");
        organization.setStatus(OrganizationStatus.ACTIVE);
        when(organizations.findById("org-a")).thenReturn(Optional.of(organization));

        session = activeSession("session-a", user, RAW_REFRESH_TOKEN);
        when(sessions.findByRefreshTokenHashForUpdate(anyString())).thenAnswer(invocation ->
                invocation.getArgument(0).equals(session.getRefreshTokenHash())
                        ? Optional.of(session)
                        : Optional.empty());

        jwt = spy(new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 86400000));
        var provider = new DaoAuthenticationProvider(new CustomUserDetailsService(users));
        provider.setPasswordEncoder(encoder);
        AuthenticationManager manager = provider::authenticate;
        service = new AuthServiceImpl(manager, jwt, users, sessions, organizations, codec);
        response = new MockHttpServletResponse();
    }

    @Test
    void activeRefreshUsesCurrentClaimsAndRotatesOnlyTheSession() {
        user.setRole("SALES_MANAGER");

        var result = service.refreshToken(RAW_REFRESH_TOKEN, response);
        String replacement = refreshTokenFromLastCookie(response);

        assertEquals("SALES_MANAGER", jwt.extractRole(result.getAccessToken()));
        assertEquals("org-a", jwt.extractOrgId(result.getAccessToken()));
        assertNotEquals(codec.hash(RAW_REFRESH_TOKEN), session.getRefreshTokenHash());
        assertEquals(codec.hash(replacement), session.getRefreshTokenHash());
        assertTrue(session.getExpiresAt().isAfter(LocalDateTime.now().plusDays(6)));
        assertCookieSecurityAttributes(response);
        verify(sessions).saveAndFlush(session);
    }

    @Test
    void expiredRevokedInvalidAndMissingTokensAreRejectedWithoutJwt() {
        session.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        denied(RAW_REFRESH_TOKEN);
        session.setExpiresAt(LocalDateTime.now().plusDays(1));
        session.setRevokedAt(LocalDateTime.now());
        denied(RAW_REFRESH_TOKEN);
        denied("unknown-refresh");
        denied(null);
        denied(" ");

        assertTrue(lastCookie(response).contains("Max-Age=0"));
        verify(jwt, never()).generateToken(any(), any(), any());
    }

    @Test
    void disabledUserAndSuspendedOrganizationCannotRefresh() {
        user.setIsActive(false);
        denied(RAW_REFRESH_TOKEN);

        user.setIsActive(true);
        Organization suspended = new Organization();
        suspended.setOrgId("org-a");
        suspended.setStatus(OrganizationStatus.SUSPENDED);
        when(organizations.findById("org-a")).thenReturn(Optional.of(suspended));
        denied(RAW_REFRESH_TOKEN);

        verify(sessions, never()).saveAndFlush(any());
        verify(jwt, never()).generateToken(any(), any(), any());
    }

    @Test
    void rotatedTokenCannotBeReusedAndReplacementCanBeRotatedAgain() {
        service.refreshToken(RAW_REFRESH_TOKEN, response);
        String replacement = refreshTokenFromLastCookie(response);

        clearInvocations(jwt);
        denied(RAW_REFRESH_TOKEN);
        assertNotNull(service.refreshToken(replacement, new MockHttpServletResponse()).getAccessToken());
    }

    @Test
    void concurrentLockVictimFailsClosedWithoutIssuingToken() {
        when(sessions.findByRefreshTokenHashForUpdate(codec.hash(RAW_REFRESH_TOKEN)))
                .thenThrow(new CannotAcquireLockException("deadlock victim"));

        denied(RAW_REFRESH_TOKEN);

        assertTrue(lastCookie(response).contains("Max-Age=0"));
        verify(jwt, never()).generateToken(any(), any(), any());
    }

    @Test
    void logoutIsIdempotentAndRevokesOnlyMatchingSession() {
        UserSession second = activeSession("session-b", user, "other-device-refresh");

        service.logout("unrelated-user-token", response);
        assertNull(session.getRevokedAt());
        assertNull(second.getRevokedAt());
        verify(sessions, never()).save(any());

        service.logout(RAW_REFRESH_TOKEN, response);
        LocalDateTime revokedAt = session.getRevokedAt();
        service.logout(RAW_REFRESH_TOKEN, response);

        assertNotNull(revokedAt);
        assertEquals(revokedAt, session.getRevokedAt());
        assertNull(second.getRevokedAt());
        assertTrue(lastCookie(response).contains("Max-Age=0"));
        verify(sessions, times(1)).save(session);
    }

    @Test
    void repeatedLoginsCreateIndependentHashedSessionsWithDeviceMetadata() {
        service.login(new LoginRequest("fixture-worker", "fixture-password"), response, "Browser A\r\nInjected");
        String firstRawToken = refreshTokenFromLastCookie(response);
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        service.login(new LoginRequest("fixture-worker", "fixture-password"), secondResponse, "Browser B");
        String secondRawToken = refreshTokenFromLastCookie(secondResponse);

        ArgumentCaptor<UserSession> captor = ArgumentCaptor.forClass(UserSession.class);
        verify(sessions, times(2)).saveAndFlush(captor.capture());
        List<UserSession> created = captor.getAllValues();
        assertNotEquals(created.get(0).getSessionId(), created.get(1).getSessionId());
        assertNotEquals(created.get(0).getRefreshTokenHash(), created.get(1).getRefreshTokenHash());
        assertEquals(codec.hash(firstRawToken), created.get(0).getRefreshTokenHash());
        assertEquals(codec.hash(secondRawToken), created.get(1).getRefreshTokenHash());
        assertEquals(64, created.get(0).getRefreshTokenHash().length());
        assertEquals("Browser A  Injected", created.get(0).getDeviceInfo());
        assertEquals("Browser B", created.get(1).getDeviceInfo());
        assertNotEquals(firstRawToken, created.get(0).getRefreshTokenHash());
    }

    @Test
    void loginPersistenceFailureIssuesNeitherJwtNorCookie() {
        doThrow(new IllegalStateException("database unavailable")).when(sessions).saveAndFlush(any());

        assertThrows(IllegalStateException.class, () -> service.login(
                new LoginRequest("fixture-worker", "fixture-password"), response, "Browser"));

        verify(jwt, never()).generateToken(any(), any(), any());
        assertNull(response.getHeader("Set-Cookie"));
    }

    @Test
    void productionCookieCanBeConfiguredSecureWithoutChangingTheApiContract() {
        ReflectionTestUtils.setField(service, "refreshCookieSecure", true);

        service.login(new LoginRequest("fixture-worker", "fixture-password"), response, "Browser");

        assertTrue(lastCookie(response).contains("Secure"));
        assertTrue(lastCookie(response).contains("HttpOnly"));
        assertTrue(lastCookie(response).contains("SameSite=Lax"));
    }

    @Test
    void loginRejectsDisabledUserWrongPasswordAndSuspendedOrganization() {
        assertThrows(BadCredentialsException.class, () -> service.login(
                new LoginRequest("fixture-worker", "wrong"), response, null));

        user.setIsActive(false);
        assertThrows(BadCredentialsException.class, () -> service.login(
                new LoginRequest("fixture-worker", "fixture-password"), response, null));

        user.setIsActive(true);
        Organization suspended = new Organization();
        suspended.setOrgId("org-a");
        suspended.setStatus(OrganizationStatus.SUSPENDED);
        when(organizations.findById("org-a")).thenReturn(Optional.of(suspended));
        assertUnauthorized(() -> service.login(
                new LoginRequest("fixture-worker", "fixture-password"), response, null));

        verify(sessions, never()).saveAndFlush(any());
        verify(jwt, never()).generateToken(any(), any(), any());
    }

    @Test
    void systemAdminWithNullOrganizationCanLoginAndRefresh() {
        user.setRole("SYSTEM_ADMIN");
        user.setOrgId(null);

        var login = service.login(new LoginRequest("fixture-worker", "fixture-password"), response, "Console");
        var refresh = service.refreshToken(RAW_REFRESH_TOKEN, new MockHttpServletResponse());

        assertNull(login.getOrgId());
        assertNull(refresh.getOrgId());
        verify(organizations, never()).findById(anyString());
    }

    @Test
    void invalidRoleOrganizationCombinationsFailClosed() {
        user.setRole("SYSTEM_ADMIN");
        assertUnauthorized(() -> service.refreshToken(RAW_REFRESH_TOKEN, response));

        user.setRole("FIELD_AGENT");
        user.setOrgId(null);
        assertUnauthorized(() -> service.refreshToken(RAW_REFRESH_TOKEN, response));
    }

    private User tenantUser(String userId, String username, String orgId) {
        User value = new User();
        value.setUserId(userId);
        value.setUsername(username);
        value.setFullName("Fixture Worker");
        value.setOrgId(orgId);
        value.setRole("FIELD_AGENT");
        value.setIsActive(true);
        return value;
    }

    private UserSession activeSession(String id, User owner, String rawRefreshToken) {
        UserSession value = new UserSession();
        value.setSessionId(id);
        value.setUser(owner);
        value.setRefreshTokenHash(codec.hash(rawRefreshToken));
        value.setExpiresAt(LocalDateTime.now().plusDays(1));
        value.setCreatedAt(LocalDateTime.now());
        return value;
    }

    private void denied(String rawRefreshToken) {
        assertUnauthorized(() -> service.refreshToken(rawRefreshToken, response));
    }

    private void assertUnauthorized(Runnable action) {
        assertEquals(401, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }

    private String refreshTokenFromLastCookie(MockHttpServletResponse servletResponse) {
        String cookie = lastCookie(servletResponse);
        String prefix = "refreshToken=";
        int start = cookie.indexOf(prefix) + prefix.length();
        return cookie.substring(start, cookie.indexOf(';', start));
    }

    private String lastCookie(MockHttpServletResponse servletResponse) {
        List<String> cookies = servletResponse.getHeaders("Set-Cookie");
        assertFalse(cookies.isEmpty());
        return cookies.get(cookies.size() - 1);
    }

    private void assertCookieSecurityAttributes(MockHttpServletResponse servletResponse) {
        String cookie = lastCookie(servletResponse);
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Path=/api/auth"));
        assertTrue(cookie.contains("Max-Age=604800"));
    }
}
