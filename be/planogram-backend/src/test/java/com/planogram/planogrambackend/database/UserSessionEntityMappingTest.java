package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.auth.dto.response.AuthResponse;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.LockModeType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Lock;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class UserSessionEntityMappingTest {

    @Test
    void mapsTheCanonicalUserSessionTable() {
        Table table = UserSession.class.getAnnotation(Table.class);
        assertEquals("user_session", table.name());
        assertEquals("uq_user_session_token", table.uniqueConstraints()[0].name());
        assertArrayEquals(new String[]{"RefreshTokenHash"}, table.uniqueConstraints()[0].columnNames());

        assertColumn("sessionId", "SessionID", false, 64);
        assertColumn("refreshTokenHash", "RefreshTokenHash", false, 255);
        assertColumn("expiresAt", "ExpiresAt", false, 255);
        assertColumn("revokedAt", "RevokedAt", true, 255);
        assertColumn("deviceInfo", "DeviceInfo", true, 500);
        assertColumn("createdAt", "CreatedAt", false, 255);
        assertThrows(NoSuchFieldException.class, () -> UserSession.class.getDeclaredField("orgId"));
        assertThrows(NoSuchFieldException.class, () -> UserSession.class.getDeclaredField("updatedAt"));
    }

    @Test
    void mapsRequiredLazyUserRelationWithoutCascade() {
        Field user = field("user");
        ManyToOne relation = user.getAnnotation(ManyToOne.class);
        JoinColumn join = user.getAnnotation(JoinColumn.class);

        assertNotNull(relation);
        assertEquals(FetchType.LAZY, relation.fetch());
        assertFalse(relation.optional());
        assertEquals(0, relation.cascade().length);
        assertEquals("UserID", join.name());
        assertFalse(join.nullable());
    }

    @Test
    void refreshLookupUsesPessimisticWriteLock() throws NoSuchMethodException {
        var method = UserSessionRepository.class.getMethod(
                "findByRefreshTokenHashForUpdate", String.class);
        assertEquals(Optional.class, method.getReturnType());
        assertEquals(LockModeType.PESSIMISTIC_WRITE, method.getAnnotation(Lock.class).value());
    }

    @Test
    void authenticationResponseDoesNotExposeSessionSecrets() {
        Set<String> fields = Arrays.stream(AuthResponse.class.getDeclaredFields())
                .map(Field::getName)
                .collect(Collectors.toSet());
        assertEquals(Set.of("accessToken", "username", "role", "orgId"), fields);
        assertFalse(fields.contains("refreshTokenHash"));
        assertFalse(fields.contains("sessionId"));
    }

    private void assertColumn(String fieldName, String name, boolean nullable, int length) {
        Column column = field(fieldName).getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals(name, column.name());
        assertEquals(nullable, column.nullable());
        assertEquals(length, column.length());
    }

    private Field field(String name) {
        try {
            return UserSession.class.getDeclaredField(name);
        } catch (NoSuchFieldException exception) {
            throw new AssertionError("Missing UserSession." + name, exception);
        }
    }
}
