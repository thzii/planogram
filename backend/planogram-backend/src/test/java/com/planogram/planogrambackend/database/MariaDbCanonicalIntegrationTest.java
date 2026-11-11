package com.planogram.planogrambackend.database;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserSession;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import com.planogram.planogrambackend.auth.service.AuthService;
import com.planogram.planogrambackend.auth.service.RefreshTokenCodec;
import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.category.entity.Category;
import com.planogram.planogrambackend.category.repository.CategoryRepository;
import com.planogram.planogrambackend.organization.entity.Organization;
import com.planogram.planogrambackend.organization.entity.OrganizationStatus;
import com.planogram.planogrambackend.organization.entity.SubscriptionPlan;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.entity.PlanogramProduct;
import com.planogram.planogrambackend.planogram.entity.PlanogramStatus;
import com.planogram.planogrambackend.planogram.repository.PlanogramProductRepository;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.product.entity.Product;
import com.planogram.planogrambackend.product.entity.ProductImage;
import com.planogram.planogrambackend.product.entity.ProductImageEmbedding;
import com.planogram.planogrambackend.product.enums.ProductImageEmbeddingStatus;
import com.planogram.planogrambackend.product.enums.ProductImageStatus;
import com.planogram.planogrambackend.product.repository.ProductImageEmbeddingRepository;
import com.planogram.planogrambackend.product.repository.ProductImageRepository;
import com.planogram.planogrambackend.product.repository.ProductRepository;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;
import com.planogram.planogrambackend.store.entity.UserStoreId;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.repository.UserStoreRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RETAILVISION_MARIADB_IT", matches = "true")
class MariaDbCanonicalIntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private OrganizationRepository organizations;
    @Autowired private UserRepository users;
    @Autowired private StoreRepository stores;
    @Autowired private UserStoreRepository userStores;
    @Autowired private BrandRepository brands;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private ProductImageRepository images;
    @Autowired private ProductImageEmbeddingRepository embeddings;
    @Autowired private PlanogramRepository planograms;
    @Autowired private PlanogramProductRepository planogramProducts;
    @Autowired private UserSessionRepository sessions;
    @Autowired private AuthService authService;
    @Autowired private RefreshTokenCodec tokenCodec;

    @BeforeEach
    @AfterEach
    void cleanCanonicalData() {
        for (String table : List.of("planogram_product", "planogram", "product_image_embedding",
                "product_image", "product", "user_store", "user_session", "store", "user",
                "brand", "category", "organization")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    void removingTrialRoleDisablesAccountsRevokesSessionsAndIsRepeatable() throws Exception {
        jdbc.execute("ALTER TABLE `user` MODIFY COLUMN Role ENUM('SYSTEM_ADMIN','ADMIN','SALES_MANAGER','FIELD_AGENT','TRIAL_USER') NOT NULL");
        organizations.saveAndFlush(organization("migration-org", OrganizationStatus.ACTIVE));
        jdbc.update("INSERT INTO `user` (UserID,OrgID,Role,Username,PasswordHash,FullName,IsActive) VALUES (?,?,?,?,?,?,?)",
                "retired-user", "migration-org", "TRIAL_USER", "retired-user", "fixture", "Retired account", true);
        jdbc.update("INSERT INTO `user` (UserID,OrgID,Role,Username,PasswordHash,FullName,IsActive) VALUES (?,?,?,?,?,?,?)",
                "existing-agent", "migration-org", "FIELD_AGENT", "existing-agent", "fixture", "Existing agent", true);
        jdbc.update("INSERT INTO user_session (SessionID,UserID,RefreshTokenHash,ExpiresAt) VALUES (?,?,?,?)",
                "retired-session", "retired-user", "fixture-token-hash", LocalDateTime.now().plusDays(1));
        for (int run = 0; run < 2; run++) {
            try (var connection = jdbc.getDataSource().getConnection()) {
                org.springframework.jdbc.datasource.init.ScriptUtils.executeSqlScript(connection,
                        new org.springframework.core.io.FileSystemResource("database/migrations/004_remove_trial_user.sql"));
            }
        }
        assertEquals("FIELD_AGENT", jdbc.queryForObject("SELECT Role FROM `user` WHERE UserID='retired-user'", String.class));
        assertEquals(0, jdbc.queryForObject("SELECT IsActive FROM `user` WHERE UserID='retired-user'", Integer.class));
        assertNotNull(jdbc.queryForObject("SELECT RevokedAt FROM user_session WHERE SessionID='retired-session'", java.sql.Timestamp.class));
        assertEquals(1, jdbc.queryForObject("SELECT IsActive FROM `user` WHERE UserID='existing-agent'", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM `user`", Integer.class));
        assertFalse(jdbc.queryForObject("SELECT COLUMN_TYPE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='user' AND COLUMN_NAME='Role'", String.class).contains("TRIAL_USER"));
    }

    @Test
    void repositoriesPersistTheCanonicalRelationshipGraph() {
        Organization orgA = organization("it-org-a", OrganizationStatus.ACTIVE);
        Organization orgB = organization("it-org-b", OrganizationStatus.ACTIVE);
        organizations.saveAllAndFlush(List.of(orgA, orgB));

        User user = tenantUser("it-user-a", "it-worker", orgA.getOrgId());
        users.saveAndFlush(user);
        Store storeA = store("it-store-a", "STORE-A", orgA.getOrgId());
        Store storeB = store("it-store-b", "STORE-B", orgB.getOrgId());
        stores.saveAllAndFlush(List.of(storeA, storeB));

        UserStore assignment = new UserStore();
        assignment.setId(new UserStoreId(user.getUserId(), storeA.getStoreId()));
        assignment.setUser(user);
        assignment.setStore(storeA);
        assignment.setAssignedBy(user.getUserId());
        userStores.saveAndFlush(assignment);

        Brand brand = new Brand();
        brand.setBrandId("it-brand");
        brand.setBrandName("Integration Brand");
        brands.saveAndFlush(brand);
        Category category = new Category();
        category.setCategoryId("it-category");
        category.setCategoryName("Integration Category");
        categories.saveAndFlush(category);

        Product productA = product("it-product-a", "SKU-SHARED", orgA.getOrgId(), brand, category);
        Product productB = product("it-product-b", "SKU-SHARED", orgB.getOrgId(), brand, category);
        products.saveAllAndFlush(List.of(productA, productB));

        ProductImage image = new ProductImage();
        image.setProductImageId("it-image");
        image.setProduct(productA);
        image.setImageUrl("/api/media/files/it-org-a/product/it-image");
        image.setObjectKey("it-org-a/product/it-image.jpg");
        image.setStatus(ProductImageStatus.ACTIVE);
        images.saveAndFlush(image);

        ProductImageEmbedding embedding = embedding("it-embedding", image);
        embeddings.saveAndFlush(embedding);

        Planogram planogram = planogram("it-planogram", "PLAN-A", storeA);
        planograms.saveAndFlush(planogram);
        PlanogramProduct block = new PlanogramProduct();
        block.setPlanogramProductId("it-block");
        block.setPlanogram(planogram);
        block.setProduct(productA);
        block.setExpectedQuantity(3);
        block.setExpectedRow(1);
        block.setExpectedOrder(1);
        planogramProducts.saveAndFlush(block);

        UserSession session = new UserSession();
        session.setSessionId("it-session");
        session.setUser(user);
        session.setRefreshTokenHash(tokenCodec.hash("integration-refresh"));
        session.setExpiresAt(LocalDateTime.now().plusDays(1));
        sessions.saveAndFlush(session);

        assertEquals(1, userStores.count());
        assertEquals(2, products.count());
        assertEquals(1, images.count());
        assertEquals(1, embeddings.count());
        assertEquals(1, planograms.count());
        assertEquals(1, planogramProducts.count());
        assertEquals(1, sessions.count());
        assertTrue(products.findByProductIdAndOrgId(productA.getProductId(), orgA.getOrgId()).isPresent());
        assertTrue(products.findByProductIdAndOrgId(productA.getProductId(), orgB.getOrgId()).isEmpty());
        assertTrue(stores.findByStoreIdAndOrgId(storeA.getStoreId(), orgB.getOrgId()).isEmpty());
        assertTrue(planograms.findByPlanogramIdAndStoreOrgId(planogram.getPlanogramId(), orgB.getOrgId()).isEmpty());
    }

    @Test
    void mariaDbEnforcesCanonicalForeignKeysAndUniqueKeys() {
        Organization orgA = organization("it-org-a", OrganizationStatus.ACTIVE);
        Organization orgB = organization("it-org-b", OrganizationStatus.ACTIVE);
        organizations.saveAllAndFlush(List.of(orgA, orgB));
        User user = tenantUser("it-user-a", "it-worker", orgA.getOrgId());
        users.saveAndFlush(user);
        Store store = store("it-store-a", "STORE-A", orgA.getOrgId());
        stores.saveAndFlush(store);

        Product first = product("it-product-a", "SKU-UNIQUE", orgA.getOrgId(), null, null);
        Product sameSkuOtherOrg = product("it-product-b", "SKU-UNIQUE", orgB.getOrgId(), null, null);
        products.saveAllAndFlush(List.of(first, sameSkuOtherOrg));
        assertThrows(DataIntegrityViolationException.class, () ->
                products.saveAndFlush(product("it-product-duplicate", "SKU-UNIQUE", orgA.getOrgId(), null, null)));

        Planogram firstPlanogram = planogram("it-planogram-a", "PLAN-UNIQUE", store);
        planograms.saveAndFlush(firstPlanogram);
        assertThrows(DataIntegrityViolationException.class, () ->
                planograms.saveAndFlush(planogram("it-planogram-b", "PLAN-UNIQUE", store)));

        UserStore assignment = new UserStore();
        assignment.setId(new UserStoreId(user.getUserId(), store.getStoreId()));
        assignment.setUser(user);
        assignment.setStore(store);
        userStores.saveAndFlush(assignment);
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO user_store(UserID, StoreID, AssignedAt, IsActive, CreatedAt, UpdatedAt)
                VALUES (?, ?, NOW(), TRUE, NOW(), NOW())
                """, user.getUserId(), store.getStoreId()));

        ProductImage image = new ProductImage();
        image.setProductImageId("it-image");
        image.setProduct(first);
        image.setImageUrl("/image");
        image.setObjectKey("image-key");
        images.saveAndFlush(image);
        embeddings.saveAndFlush(embedding("it-embedding-a", image));
        assertThrows(DataIntegrityViolationException.class, () ->
                embeddings.saveAndFlush(embedding("it-embedding-b", image)));

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO user_session(SessionID, UserID, RefreshTokenHash, ExpiresAt, CreatedAt)
                VALUES ('invalid-fk-session', 'missing-user', 'invalid-fk-hash', NOW() + INTERVAL 1 DAY, NOW())
                """));
    }

    @Test
    void realLoginRefreshLogoutAndMultipleSessionsWork() {
        Organization org = organization("it-org-a", OrganizationStatus.ACTIVE);
        organizations.saveAndFlush(org);
        User user = tenantUser("it-user-a", "it-worker", org.getOrgId());
        users.saveAndFlush(user);

        MockHttpServletResponse laptopResponse = new MockHttpServletResponse();
        authService.login(new LoginRequest(user.getUsername(), "integration-password"), laptopResponse, "Laptop");
        String laptopToken = refreshCookie(laptopResponse);
        MockHttpServletResponse phoneResponse = new MockHttpServletResponse();
        authService.login(new LoginRequest(user.getUsername(), "integration-password"), phoneResponse, "Phone");
        String phoneToken = refreshCookie(phoneResponse);

        List<UserSession> persisted = sessions.findAllByUserUserIdOrderByCreatedAtDesc(user.getUserId());
        assertEquals(2, persisted.size());
        assertNotEquals(laptopToken, phoneToken);
        assertTrue(persisted.stream().noneMatch(value -> value.getRefreshTokenHash().equals(laptopToken)));
        assertTrue(persisted.stream().anyMatch(value -> value.getRefreshTokenHash().equals(tokenCodec.hash(laptopToken))));

        MockHttpServletResponse rotatedResponse = new MockHttpServletResponse();
        assertNotNull(authService.refreshToken(laptopToken, rotatedResponse).getAccessToken());
        String rotatedLaptopToken = refreshCookie(rotatedResponse);
        assertUnauthorized(() -> authService.refreshToken(laptopToken, new MockHttpServletResponse()));

        authService.logout(rotatedLaptopToken, new MockHttpServletResponse());
        assertUnauthorized(() -> authService.refreshToken(rotatedLaptopToken, new MockHttpServletResponse()));
        assertNotNull(authService.refreshToken(phoneToken, new MockHttpServletResponse()).getAccessToken());
    }

    @Test
    void inactiveAccountsAndInvalidOrganizationStatesCannotRefresh() {
        Organization org = organization("it-org-a", OrganizationStatus.ACTIVE);
        organizations.saveAndFlush(org);
        User user = tenantUser("it-user-a", "it-worker", org.getOrgId());
        users.saveAndFlush(user);
        MockHttpServletResponse response = new MockHttpServletResponse();
        authService.login(new LoginRequest(user.getUsername(), "integration-password"), response, "Browser");
        String rawToken = refreshCookie(response);

        user.setIsActive(false);
        users.saveAndFlush(user);
        assertUnauthorized(() -> authService.refreshToken(rawToken, new MockHttpServletResponse()));

        user.setIsActive(true);
        users.saveAndFlush(user);
        org.setStatus(OrganizationStatus.SUSPENDED);
        organizations.saveAndFlush(org);
        assertUnauthorized(() -> authService.refreshToken(rawToken, new MockHttpServletResponse()));
    }

    @Test
    void systemAdminWithNullOrganizationUsesCanonicalSession() {
        User admin = tenantUser("it-system-admin", "it-system-admin", null);
        admin.setRole("SYSTEM_ADMIN");
        users.saveAndFlush(admin);

        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        var login = authService.login(new LoginRequest(admin.getUsername(), "integration-password"),
                loginResponse, "Admin Console");
        var refresh = authService.refreshToken(refreshCookie(loginResponse), new MockHttpServletResponse());

        assertNull(login.getOrgId());
        assertNull(refresh.getOrgId());
        assertEquals(1, sessions.findAllByUserUserIdOrderByCreatedAtDesc(admin.getUserId()).size());
    }

    @RepeatedTest(10)
    void concurrentRefreshAllowsOnlyOneRotation() throws Exception {
        Organization org = organization("it-org-a", OrganizationStatus.ACTIVE);
        organizations.saveAndFlush(org);
        User user = tenantUser("it-user-a", "it-worker", org.getOrgId());
        users.saveAndFlush(user);
        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        authService.login(new LoginRequest(user.getUsername(), "integration-password"), loginResponse, "Browser");
        String rawToken = refreshCookie(loginResponse);
        String originalHash = tokenCodec.hash(rawToken);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> refreshConcurrently(rawToken, ready, start));
            var second = executor.submit(() -> refreshConcurrently(rawToken, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<RefreshAttempt> attempts = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));

            assertEquals(1, attempts.stream().filter(RefreshAttempt::success).count());
            assertEquals(1, attempts.stream().filter(attempt -> !attempt.success()).count());
            assertEquals(1, sessions.findAllByUserUserIdOrderByCreatedAtDesc(user.getUserId()).size());
            UserSession persisted = sessions.findAllByUserUserIdOrderByCreatedAtDesc(user.getUserId()).getFirst();
            assertNotEquals(originalHash, persisted.getRefreshTokenHash());
            RefreshAttempt winner = attempts.stream().filter(RefreshAttempt::success).findFirst().orElseThrow();
            assertEquals(tokenCodec.hash(winner.rawToken()), persisted.getRefreshTokenHash());
        }
    }

    private RefreshAttempt refreshConcurrently(String rawToken, CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            assertTrue(start.await(10, TimeUnit.SECONDS));
            MockHttpServletResponse response = new MockHttpServletResponse();
            authService.refreshToken(rawToken, response);
            return new RefreshAttempt(true, refreshCookie(response));
        } catch (ResponseStatusException exception) {
            return new RefreshAttempt(false, null);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private Organization organization(String id, OrganizationStatus status) {
        Organization value = new Organization();
        value.setOrgId(id);
        value.setOrgName(id);
        value.setSubscriptionPlan(SubscriptionPlan.TRIAL);
        value.setStatus(status);
        return value;
    }

    private User tenantUser(String id, String username, String orgId) {
        User value = new User();
        value.setUserId(id);
        value.setOrgId(orgId);
        value.setRole("FIELD_AGENT");
        value.setUsername(username);
        value.setPasswordHash(new BCryptPasswordEncoder().encode("integration-password"));
        value.setFullName(username);
        value.setIsActive(true);
        return value;
    }

    private Store store(String id, String code, String orgId) {
        Store value = new Store();
        value.setStoreId(id);
        value.setStoreCode(code);
        value.setStoreName(code);
        value.setOrgId(orgId);
        value.setIsActive(true);
        return value;
    }

    private Product product(String id, String sku, String orgId, Brand brand, Category category) {
        Product value = new Product();
        value.setProductId(id);
        value.setSkuCode(sku);
        value.setProductName(id);
        value.setOrgId(orgId);
        value.setBrand(brand);
        value.setCategory(category);
        value.setIsActive(true);
        return value;
    }

    private ProductImageEmbedding embedding(String id, ProductImage image) {
        ProductImageEmbedding value = new ProductImageEmbedding();
        value.setEmbeddingId(id);
        value.setProductImage(image);
        value.setModelName("dinov2_vits14");
        value.setModelVersion("main");
        value.setEmbeddingType("IMAGE_FEATURE");
        value.setPreprocessingVersion("dinov2-default-224-v1");
        value.setVectorDimension(384);
        value.setStatus(ProductImageEmbeddingStatus.PROCESSING);
        return value;
    }

    private Planogram planogram(String id, String code, Store store) {
        Planogram value = new Planogram();
        value.setPlanogramId(id);
        value.setStore(store);
        value.setCode(code);
        value.setName(code);
        value.setValidFrom(LocalDate.now());
        value.setStatus(PlanogramStatus.DRAFT);
        value.setCreatedBy("it-user-a");
        return value;
    }

    private String refreshCookie(MockHttpServletResponse response) {
        List<String> cookies = response.getHeaders("Set-Cookie");
        assertFalse(cookies.isEmpty());
        String cookie = cookies.getLast();
        int start = cookie.indexOf("refreshToken=") + "refreshToken=".length();
        return cookie.substring(start, cookie.indexOf(';', start));
    }

    private void assertUnauthorized(Runnable action) {
        assertEquals(401, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }

    private record RefreshAttempt(boolean success, String rawToken) {
    }
}
