package com.planogram.planogrambackend.common.config;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.entity.SubscriptionPlan;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
@ConditionalOnProperty(name = "DEV_SEED_ENABLED", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class LocalDevelopmentSeeder implements ApplicationRunner {

    static final String ORGANIZATION_ID = "org-local-dev";
    static final String ORGANIZATION_NAME = "RetailVision Local Development";
    static final String ADMIN_USER_ID = "user-local-admin";
    static final String STORE_ID = "store-local-demo";
    static final String STORE_CODE = "LOCAL-DEMO";

    private final OrganizationRepository organizations;
    private final UserRepository users;
    private final StoreRepository stores;
    private final PasswordEncoder passwordEncoder;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    @Value("${DEV_SEED_ADMIN_USERNAME:dev.admin}")
    private String adminUsername;

    @Value("${DEV_SEED_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        requireCanonicalDevelopmentDatabase(datasourceUrl);

        Organization organization = seedOrganization();
        User admin = seedAdmin(organization);
        seedStore(organization, admin);

        log.info("Local development seed is ready: organization={}, admin={}, store={}",
                organization.getOrgId(), admin.getUsername(), STORE_ID);
    }

    private Organization seedOrganization() {
        return organizations.findById(ORGANIZATION_ID).orElseGet(() -> {
            if (organizations.findByOrgName(ORGANIZATION_NAME).isPresent()) {
                throw new IllegalStateException("Development organization name already belongs to another ID");
            }
            Organization organization = new Organization();
            organization.setOrgId(ORGANIZATION_ID);
            organization.setOrgName(ORGANIZATION_NAME);
            organization.setSubscriptionPlan(SubscriptionPlan.PREMIUM);
            organization.setStatus(OrganizationStatus.ACTIVE);
            return organizations.save(organization);
        });
    }

    private User seedAdmin(Organization organization) {
        User byId = users.findById(ADMIN_USER_ID).orElse(null);
        User byUsername = users.findByUsernameBypassTenant(adminUsername).orElse(null);
        if (byId != null || byUsername != null) {
            if (byId == null || byUsername == null || !byId.getUserId().equals(byUsername.getUserId())
                    || !organization.getOrgId().equals(byId.getOrgId())
                    || byId.getRole() != UserRole.ADMIN || !Boolean.TRUE.equals(byId.getIsActive())) {
                throw new IllegalStateException("Development ADMIN identity conflicts with an existing user");
            }
            return byId;
        }

        if (!StringUtils.hasText(adminPassword) || adminPassword.startsWith("<")) {
            throw new IllegalStateException("DEV_SEED_ADMIN_PASSWORD is required for the first development seed");
        }

        User admin = new User();
        admin.setUserId(ADMIN_USER_ID);
        admin.setOrgId(organization.getOrgId());
        admin.setRole(UserRole.ADMIN.name());
        admin.setUsername(adminUsername);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setFullName("Local Development Admin");
        admin.setIsActive(true);
        return users.save(admin);
    }

    private void seedStore(Organization organization, User admin) {
        Store existing = stores.findById(STORE_ID).orElse(null);
        if (existing != null) {
            if (!organization.getOrgId().equals(existing.getOrgId())
                    || !STORE_CODE.equals(existing.getStoreCode())) {
                throw new IllegalStateException("Development Store ID conflicts with an existing Store");
            }
            return;
        }
        if (stores.existsByStoreCodeAndOrgId(STORE_CODE, organization.getOrgId())) {
            throw new IllegalStateException("Development Store code already belongs to another Store ID");
        }

        Store store = new Store();
        store.setStoreId(STORE_ID);
        store.setOrgId(organization.getOrgId());
        store.setStoreCode(STORE_CODE);
        store.setStoreName("RetailVision Local Demo Store");
        store.setRegion("LOCAL");
        store.setIsActive(true);
        store.setCreatedBy(admin.getUserId());
        store.setUpdatedBy(admin.getUserId());
        stores.save(store);
    }

    static void requireCanonicalDevelopmentDatabase(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.matches("(?i)^jdbc:mariadb://[^/]+/retailvision_dev(?:[?].*)?$")) {
            throw new IllegalStateException(
                    "Development seed is allowed only against the retailvision_dev database");
        }
    }
}
