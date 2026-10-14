package com.planogram.planogrambackend.auth;

import com.planogram.planogrambackend.auth.dto.request.ForgotPasswordRequest;
import com.planogram.planogrambackend.auth.dto.request.ResetPasswordRequest;
import com.planogram.planogrambackend.auth.entity.PasswordResetToken;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.auth.repository.PasswordResetTokenRepository;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import com.planogram.planogrambackend.auth.service.PasswordResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {
    private UserRepository users;
    private PasswordResetTokenRepository tokens;
    private UserSessionRepository sessions;
    private PasswordEncoder encoder;
    private JavaMailSender mail;
    private PasswordResetService service;

    @BeforeEach
    void setup() {
        users = mock(UserRepository.class);
        tokens = mock(PasswordResetTokenRepository.class);
        sessions = mock(UserSessionRepository.class);
        encoder = mock(PasswordEncoder.class);
        mail = mock(JavaMailSender.class);
        service = new PasswordResetService(users, tokens, sessions, encoder, mail);
    }

    @Test
    void unknownEmailUsesTheSameSuccessfulFlowWithoutCreatingToken() {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("missing@example.com");
        when(users.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.requestReset(request));

        verifyNoInteractions(tokens, sessions, encoder, mail);
    }

    @Test
    void validOneTimeTokenChangesPasswordAndRevokesSessions() {
        User user = new User();
        user.setUserId("user-a");
        user.setIsActive(true);
        user.setPasswordHash("old-hash");
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        PasswordResetToken secondToken = new PasswordResetToken();
        secondToken.setUser(user);
        secondToken.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        UserSession session = new UserSession();
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken("raw-token");
        request.setNewPassword("new-password");
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.of(token));
        when(tokens.findAllByUserUserIdAndUsedAtIsNull("user-a")).thenReturn(List.of(token, secondToken));
        when(sessions.findAllByUserUserIdOrderByCreatedAtDesc("user-a")).thenReturn(List.of(session));
        when(encoder.matches("new-password", "old-hash")).thenReturn(false);
        when(encoder.encode("new-password")).thenReturn("new-hash");

        service.resetPassword(request);

        assertEquals("new-hash", user.getPasswordHash());
        assertNotNull(token.getUsedAt());
        assertNotNull(secondToken.getUsedAt());
        assertNotNull(session.getRevokedAt());
        verify(users).save(user);
    }

    @Test
    void expiredOrUsedTokenIsRejected() {
        PasswordResetToken token = new PasswordResetToken();
        User user = new User();
        user.setIsActive(true);
        token.setUser(user);
        token.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken("expired");
        request.setNewPassword("new-password");
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.of(token));

        assertThrows(ResponseStatusException.class, () -> service.resetPassword(request));
        verifyNoInteractions(sessions, encoder);
    }
}
