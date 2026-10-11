package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.dto.response.AuthResponse;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import com.planogram.planogrambackend.common.security.JwtUtil;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private static final int REFRESH_TOKEN_EXPIRATION_DAYS = 7;
    private static final String REFRESH_COOKIE_NAME = "refreshToken";

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final OrganizationRepository organizationRepository;
    private final RefreshTokenCodec refreshTokenCodec;

    @Value("${AUTH_REFRESH_COOKIE_SECURE:false}")
    private boolean refreshCookieSecure;

    @Value("${AUTH_REFRESH_COOKIE_SAME_SITE:Lax}")
    private String refreshCookieSameSite = "Lax";

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, HttpServletResponse response, String deviceInfo) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                request.getUsername(), request.getPassword()));

        User user = userRepository.findByUsernameBypassTenant(request.getUsername())
                .orElseThrow(() -> unauthorized("Invalid credentials"));
        validateUserAndOrganization(user);

        RefreshTokenCodec.IssuedRefreshToken refreshToken = refreshTokenCodec.issue();
        LocalDateTime now = LocalDateTime.now();
        UserSession session = new UserSession();
        session.setSessionId(UUID.randomUUID().toString());
        session.setUser(user);
        session.setRefreshTokenHash(refreshToken.hash());
        session.setExpiresAt(now.plusDays(REFRESH_TOKEN_EXPIRATION_DAYS));
        session.setDeviceInfo(normalizeDeviceInfo(deviceInfo));
        session.setCreatedAt(now);

        user.setLastLoginAt(now);
        userRepository.save(user);
        sessionRepository.saveAndFlush(session);

        String accessToken = issueAccessToken(user);
        setRefreshTokenCookie(response, refreshToken.rawValue());
        return response(accessToken, user);
    }

    @Override
    @Transactional
    public AuthResponse refreshToken(String rawRefreshToken, HttpServletResponse response) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            clearRefreshTokenCookie(response);
            throw unauthorized("Refresh token is missing");
        }

        String tokenHash;
        try {
            tokenHash = refreshTokenCodec.hash(rawRefreshToken);
        } catch (IllegalArgumentException exception) {
            clearRefreshTokenCookie(response);
            throw unauthorized("Invalid refresh token");
        }

        UserSession session;
        try {
            session = sessionRepository.findByRefreshTokenHashForUpdate(tokenHash)
                    .orElseThrow(() -> {
                        clearRefreshTokenCookie(response);
                        return unauthorized("Invalid refresh token");
                    });
        } catch (PessimisticLockingFailureException exception) {
            clearRefreshTokenCookie(response);
            throw unauthorized("Refresh token rotation is already in progress");
        }
        LocalDateTime now = LocalDateTime.now();
        if (session.getRevokedAt() != null) {
            clearRefreshTokenCookie(response);
            throw unauthorized("Refresh token is revoked");
        }
        if (session.getExpiresAt() == null || !session.getExpiresAt().isAfter(now)) {
            clearRefreshTokenCookie(response);
            throw unauthorized("Refresh token expired");
        }

        User user = session.getUser();
        try {
            validateUserAndOrganization(user);
        } catch (ResponseStatusException exception) {
            clearRefreshTokenCookie(response);
            throw exception;
        }

        RefreshTokenCodec.IssuedRefreshToken replacement = refreshTokenCodec.issue();
        session.setRefreshTokenHash(replacement.hash());
        session.setExpiresAt(now.plusDays(REFRESH_TOKEN_EXPIRATION_DAYS));
        sessionRepository.saveAndFlush(session);

        String accessToken = issueAccessToken(user);
        setRefreshTokenCookie(response, replacement.rawValue());
        return response(accessToken, user);
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken, HttpServletResponse response) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String tokenHash;
            try {
                tokenHash = refreshTokenCodec.hash(rawRefreshToken);
            } catch (IllegalArgumentException exception) {
                clearRefreshTokenCookie(response);
                return;
            }
            sessionRepository.findByRefreshTokenHashForUpdate(tokenHash).ifPresent(session -> {
                if (session.getRevokedAt() == null) {
                    session.setRevokedAt(LocalDateTime.now());
                    sessionRepository.save(session);
                }
            });
        }
        clearRefreshTokenCookie(response);
    }

    private void validateUserAndOrganization(User user) {
        if (user == null || !Boolean.TRUE.equals(user.getIsActive()) || user.getRole() == null) {
            throw unauthorized("User is not active");
        }
        if (user.getRole() == UserRole.SYSTEM_ADMIN) {
            if (user.getOrgId() != null) {
                throw unauthorized("SYSTEM_ADMIN organization is invalid");
            }
            return;
        }
        if (user.getOrgId() == null || user.getOrgId().isBlank()) {
            throw unauthorized("User organization is invalid");
        }
        boolean activeOrganization = organizationRepository.findById(user.getOrgId())
                .map(organization -> organization.getStatus() == OrganizationStatus.ACTIVE)
                .orElse(false);
        if (!activeOrganization) {
            throw unauthorized("Organization is not active");
        }
    }

    private String issueAccessToken(User user) {
        return jwtUtil.generateToken(user.getUsername(), user.getOrgId(), user.getRole().name());
    }

    private AuthResponse response(String accessToken, User user) {
        return new AuthResponse(accessToken, user.getUsername(), user.getRole().name(), user.getOrgId());
    }

    private String normalizeDeviceInfo(String value) {
        if (value == null) return null;
        String normalized = value.replace('\r', ' ').replace('\n', ' ').trim();
        if (normalized.isEmpty()) return null;
        return normalized.substring(0, Math.min(normalized.length(), 500));
    }

    private ResponseStatusException unauthorized(String reason) {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, reason);
    }

    private void setRefreshTokenCookie(HttpServletResponse response, String refreshToken) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, refreshToken)
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(refreshCookieSameSite)
                .path("/api/auth")
                .maxAge(Duration.ofDays(REFRESH_TOKEN_EXPIRATION_DAYS))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshTokenCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(refreshCookieSameSite)
                .path("/api/auth")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
