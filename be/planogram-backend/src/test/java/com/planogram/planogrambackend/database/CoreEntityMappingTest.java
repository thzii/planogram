package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.common.entity.BaseEntity;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.entity.SubscriptionPlan;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import com.planogram.planogrambackend.store.entity.UserStoreId;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CoreEntityMappingTest {

    @Test
    void baseEntityContainsOnlySharedTimestamps() {
        Set<String> fields = Arrays.stream(BaseEntity.class.getDeclaredFields())
                .map(Field::getName).collect(Collectors.toSet());
        assertEquals(Set.of("createdAt", "updatedAt"), fields);
        assertFalse(fields.contains("orgId"));
        assertColumn(BaseEntity.class, "createdAt", "CreatedAt", false, 255);
        assertColumn(BaseEntity.class, "updatedAt", "UpdatedAt", false, 255);
    }

    @Test
    void organizationMatchesCanonicalColumnsAndEnums() {
        assertEquals("organization", Organization.class.getAnnotation(Table.class).name());
        assertColumn(Organization.class, "orgId", "OrgID", false, 64);
        assertColumn(Organization.class, "orgName", "OrgName", false, 255);
        assertColumn(Organization.class, "contactName", "ContactName", true, 150);
        assertColumn(Organization.class, "contactEmail", "ContactEmail", true, 255);
        assertColumn(Organization.class, "contactPhone", "ContactPhone", true, 30);
        assertEnumString(Organization.class, "subscriptionPlan", SubscriptionPlan.class,
                Set.of("TRIAL", "PREMIUM"));
        assertEnumString(Organization.class, "status", OrganizationStatus.class,
                Set.of("ACTIVE", "INACTIVE", "SUSPENDED"));
    }

    @Test
    void userMatchesCanonicalColumnsAndKeepsSessionStateTransient() {
        assertEquals("`user`", User.class.getAnnotation(Table.class).name());
        assertColumn(User.class, "userId", "UserID", false, 64);
        assertColumn(User.class, "orgId", "OrgID", true, 64);
        assertColumn(User.class, "username", "Username", false, 100);
        assertColumn(User.class, "passwordHash", "PasswordHash", false, 255);
        assertColumn(User.class, "fullName", "FullName", false, 200);
        assertColumn(User.class, "email", "Email", true, 255);
        assertColumn(User.class, "phone", "Phone", true, 30);
        assertEnumString(User.class, "role", UserRole.class,
                Set.of("SYSTEM_ADMIN", "ADMIN", "SALES_MANAGER", "FIELD_AGENT", "TRIAL_USER"));
        assertNotNull(field(User.class, "refreshToken").getAnnotation(Transient.class));
        assertNotNull(field(User.class, "refreshTokenExpiry").getAnnotation(Transient.class));
    }

    @Test
    void storeUsesDirectOrganizationOwnership() {
        assertEquals("store", Store.class.getAnnotation(Table.class).name());
        assertColumn(Store.class, "storeId", "StoreID", false, 64);
        assertColumn(Store.class.getSuperclass(), "orgId", "OrgID", false, 64);
        assertColumn(Store.class, "storeCode", "StoreCode", true, 100);
        assertColumn(Store.class, "storeName", "StoreName", false, 255);
        assertColumn(Store.class, "address", "Address", true, 500);
        assertThrows(NoSuchFieldException.class, () -> Store.class.getDeclaredField("storeType"));
    }

    @Test
    void userStoreUsesCompositePrimaryKeyAndMappedRelations() {
        assertEquals("user_store", UserStore.class.getAnnotation(Table.class).name());
        assertNotNull(field(UserStore.class, "id").getAnnotation(EmbeddedId.class));
        assertEquals("userId", field(UserStore.class, "user").getAnnotation(MapsId.class).value());
        assertEquals("storeId", field(UserStore.class, "store").getAnnotation(MapsId.class).value());
        assertEquals("UserID", field(UserStore.class, "user").getAnnotation(JoinColumn.class).name());
        assertEquals("StoreID", field(UserStore.class, "store").getAnnotation(JoinColumn.class).name());
        assertColumn(UserStoreId.class, "userId", "UserID", false, 64);
        assertColumn(UserStoreId.class, "storeId", "StoreID", false, 64);
        assertColumn(UserStore.class, "assignedBy", "AssignedBy", true, 64);
        assertNotEquals(new UserStoreId("user-a", "store-a"), new UserStoreId("user-a", "store-b"));
    }

    private static void assertEnumString(Class<?> owner, String fieldName, Class<? extends Enum<?>> enumType,
                                         Set<String> expectedValues) {
        Field field = field(owner, fieldName);
        assertEquals(enumType, field.getType());
        assertEquals(EnumType.STRING, field.getAnnotation(Enumerated.class).value());
        assertEquals(expectedValues, Arrays.stream(enumType.getEnumConstants())
                .map(Enum::name).collect(Collectors.toSet()));
    }

    private static void assertColumn(Class<?> owner, String fieldName, String name, boolean nullable, int length) {
        Column column = field(owner, fieldName).getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals(name, column.name());
        assertEquals(nullable, column.nullable());
        assertEquals(length, column.length());
    }

    private static Field field(Class<?> owner, String name) {
        try {
            return owner.getDeclaredField(name);
        } catch (NoSuchFieldException exception) {
            throw new AssertionError("Missing field " + owner.getSimpleName() + "." + name, exception);
        }
    }
}
