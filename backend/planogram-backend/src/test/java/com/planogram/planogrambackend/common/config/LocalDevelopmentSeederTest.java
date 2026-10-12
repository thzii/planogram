package com.planogram.planogrambackend.common.config;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocalDevelopmentSeederTest {
    private OrganizationRepository organizations;
    private UserRepository users;
    private StoreRepository stores;
    private PasswordEncoder encoder;
    private LocalDevelopmentSeeder seeder;

    @BeforeEach
    void setup() {
        organizations = mock(OrganizationRepository.class);
        users = mock(UserRepository.class);
        stores = mock(StoreRepository.class);
        encoder = mock(PasswordEncoder.class);
        seeder = new LocalDevelopmentSeeder(organizations, users, stores, encoder);
        ReflectionTestUtils.setField(seeder, "datasourceUrl",
                "jdbc:mariadb://127.0.0.1:33307/retailvision_dev");
        ReflectionTestUtils.setField(seeder, "adminUsername", "dev.admin");
        ReflectionTestUtils.setField(seeder, "adminPassword", "local-password");
    }

    @Test
    void createsCanonicalOrganizationAdminAndStoreOnce() throws Exception {
        when(organizations.findById(LocalDevelopmentSeeder.ORGANIZATION_ID)).thenReturn(Optional.empty());
        when(organizations.findByOrgName(LocalDevelopmentSeeder.ORGANIZATION_NAME)).thenReturn(Optional.empty());
        when(organizations.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(users.findById(LocalDevelopmentSeeder.ADMIN_USER_ID)).thenReturn(Optional.empty());
        when(users.findByUsernameBypassTenant("dev.admin")).thenReturn(Optional.empty());
        when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(stores.findById(LocalDevelopmentSeeder.STORE_ID)).thenReturn(Optional.empty());
        when(encoder.encode("local-password")).thenReturn("bcrypt-hash");

        seeder.run(new DefaultApplicationArguments());

        verify(encoder).encode("local-password");
        verify(organizations).save(any(Organization.class));
        verify(users).save(any(User.class));
        verify(stores).save(any(Store.class));
    }

    @Test
    void leavesExistingCanonicalFixturesUnchanged() throws Exception {
        Organization organization = new Organization();
        organization.setOrgId(LocalDevelopmentSeeder.ORGANIZATION_ID);
        User admin = new User();
        admin.setUserId(LocalDevelopmentSeeder.ADMIN_USER_ID);
        admin.setOrgId(LocalDevelopmentSeeder.ORGANIZATION_ID);
        admin.setRole(UserRole.ADMIN.name());
        admin.setUsername("dev.admin");
        admin.setIsActive(true);
        Store store = new Store();
        store.setStoreId(LocalDevelopmentSeeder.STORE_ID);
        store.setOrgId(LocalDevelopmentSeeder.ORGANIZATION_ID);
        store.setStoreCode(LocalDevelopmentSeeder.STORE_CODE);
        when(organizations.findById(LocalDevelopmentSeeder.ORGANIZATION_ID)).thenReturn(Optional.of(organization));
        when(users.findById(LocalDevelopmentSeeder.ADMIN_USER_ID)).thenReturn(Optional.of(admin));
        when(users.findByUsernameBypassTenant("dev.admin")).thenReturn(Optional.of(admin));
        when(stores.findById(LocalDevelopmentSeeder.STORE_ID)).thenReturn(Optional.of(store));

        seeder.run(new DefaultApplicationArguments());

        verify(encoder, never()).encode(any());
        verify(organizations, never()).save(any());
        verify(users, never()).save(any());
        verify(stores, never()).save(any());
    }

    @Test
    void refusesAnyDatabaseOtherThanCanonicalDevelopment() {
        ReflectionTestUtils.setField(seeder, "datasourceUrl", "jdbc:mariadb://127.0.0.1:3306/legacy_db");

        assertThrows(IllegalStateException.class,
                () -> seeder.run(new DefaultApplicationArguments()));
    }
}
