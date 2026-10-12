package com.planogram.planogrambackend.inspection;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.*;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.inspection.controller.InspectionController;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.MediaAsset;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import com.planogram.planogrambackend.inspection.mapper.InspectionMapper;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import com.planogram.planogrambackend.inspection.service.*;
import com.planogram.planogrambackend.planogram.entity.Planogram;
import com.planogram.planogrambackend.planogram.repository.PlanogramRepository;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.*;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real JWT/security/controller/service, with mocked resource repositories only. */
class InspectionReadSecurityTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;
    private InspectionService service;
    private AnalysisSessionRepository sessions;
    private PlanogramRepository planograms;
    private StoreRepository stores;
    private StoreAccessService storeAccess;
    private AnalysisSession session;
    private Planogram planogram;

    @Configuration @EnableWebMvc @Import(SecurityConfig.class)
    static class Config {
        @Bean JwtUtil jwtUtil() { return new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 60000); }
        @Bean UserDetailsService users() {
            return name -> new User(name, "unused", List.of(new SimpleGrantedAuthority("ROLE_" + name)));
        }
        @Bean UserRepository userRepository() { return SecurityTestFixtures.userRepository(); }
        @Bean JwtAuthFilter jwtAuthFilter(JwtUtil jwt, UserDetailsService users, UserRepository repository) {
            return new JwtAuthFilter(jwt, users, repository);
        }
        @Bean AnalysisSessionRepository sessions() { return mock(AnalysisSessionRepository.class); }
        @Bean PlanogramRepository planograms() { return mock(PlanogramRepository.class); }
        @Bean StoreRepository stores() { return mock(StoreRepository.class); }
        @Bean StoreAccessService storeAccess() { return mock(StoreAccessService.class); }
        @Bean InspectionService service(AnalysisSessionRepository sessions, PlanogramRepository planograms,
                                       StoreRepository stores, StoreAccessService storeAccess) {
            return new InspectionServiceImpl(sessions, mock(InspectionProducer.class), mock(PlanogramService.class),
                    planograms, stores, storeAccess);
        }
        @Bean InspectionController controller(InspectionService service) {
            return new InspectionController(service, Mappers.getMapper(InspectionMapper.class));
        }
    }

    @BeforeEach void setup() {
        context = new AnnotationConfigWebApplicationContext();context.setServletContext(new MockServletContext());
        context.register(Config.class);context.refresh();
        jwt = context.getBean(JwtUtil.class);service = context.getBean(InspectionService.class);
        sessions = context.getBean(AnalysisSessionRepository.class);planograms = context.getBean(PlanogramRepository.class);
        stores = context.getBean(StoreRepository.class);storeAccess = context.getBean(StoreAccessService.class);
        session = new AnalysisSession();session.setSessionId("session-a");session.setStatus("PROCESSING");
        session.setContext(new SessionContext("org-a", "different-creator", "store-sensitive", "planogram-sensitive"));
        MediaAsset media = new MediaAsset();media.setOriginalImageUrl("/api/media/files/org-a/inspections/11111111-1111-4111-8111-111111111111.png");
        session.setMediaAsset(media);
        when(sessions.findBySessionIdAndContextOrgId("session-a", "org-a")).thenReturn(Optional.of(session));
        Store planogramStore = new Store();planogramStore.setStoreId("store-sensitive");planogramStore.setOrgId("org-a");
        planogram = new Planogram();planogram.setStore(planogramStore);planogram.setPlanogramId("planogram-sensitive");
        when(planograms.findByPlanogramIdAndStoreOrgId("planogram-sensitive", "org-a")).thenReturn(Optional.of(planogram));
        when(stores.findByStoreIdAndOrgId("store-sensitive", "org-a")).thenReturn(Optional.of(new Store()));
        when(storeAccess.getAccessibleStoreIds()).thenReturn(List.of("store-sensitive"));
        when(sessions.findHistory(eq("org-a"), eq(List.of("store-sensitive")), isNull(), isNull(), isNull(),
                isNull(), isNull(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(session), PageRequest.of(0, 20), 1));
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach void cleanup() { context.close();TenantContext.clear();SecurityContextHolder.clearContext(); }
    private String token(String role, String org) { return "Bearer " + jwt.generateToken(role, org, role); }
    private void authenticate(String role) {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(role, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
    private void inaccessible() throws Exception {
        String body = mvc.perform(get("/api/inspections/session-a").header("Authorization", token("FIELD_AGENT", "org-a")))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        assertNoResourceDetails(body);
    }
    private void assertNoResourceDetails(String body) {
        for (String value : List.of("org-a", "different-creator", "store-sensitive", "planogram-sensitive", "/api/media/files/", "PROCESSING")) {
            assertFalse(body.contains(value), "Denied response contains resource data");
        }
    }

    @ParameterizedTest @ValueSource(strings = {"ADMIN", "FIELD_AGENT", "SALES_MANAGER", "SYSTEM_ADMIN", "TRIAL_USER"})
    void httpRoleMatrixUsesOrganizationAssignedResources(String role) throws Exception {
        boolean allowed = List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER").contains(role);
        int expected = allowed ? 200 : ("SYSTEM_ADMIN".equals(role) ? 401 : 403);
        var result = mvc.perform(get("/api/inspections/session-a").header("Authorization", token(role, "org-a")))
                .andExpect(status().is(expected)).andReturn();
        if (allowed) {
            assertTrue(result.getResponse().getContentAsString().contains("different-creator"));
            verify(planograms).findByPlanogramIdAndStoreOrgId("planogram-sensitive", "org-a");
            verify(stores).findByStoreIdAndOrgId("store-sensitive", "org-a");
        } else {
            verifyNoInteractions(sessions, planograms, stores);
            assertNoResourceDetails(result.getResponse().getContentAsString());
        }
    }

    @ParameterizedTest @ValueSource(strings = {"ADMIN", "FIELD_AGENT", "SALES_MANAGER", "SYSTEM_ADMIN", "TRIAL_USER"})
    void serviceIndependentlyEnforcesRoleMatrix(String role) {
        authenticate(role);
        if (List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER").contains(role)) assertSame(session, service.getSessionById("session-a"));
        else {
            assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.getSessionById("session-a")).getStatusCode().value());
            verifyNoInteractions(sessions, planograms, stores);
        }
    }

    @Test void noJwtAndInvalidJwtReturn401() throws Exception {
        mvc.perform(get("/api/inspections/session-a")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/inspections/session-a").header("Authorization", "Bearer invalid-fixture"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void serviceRejectsAbsentAnonymousAndMissingTenantAuthentication() {
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.getSessionById("session-a")).getStatusCode().value());
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("fixture", "anonymous",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.getSessionById("session-a")).getStatusCode().value());
        authenticate("ADMIN");TenantContext.clear();
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.getSessionById("session-a")).getStatusCode().value());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void changingResultIdAndPollingForeignSessionReturn404WithoutMetadata() throws Exception {
        for (String id : List.of("session-b", "missing")) {
            String body = mvc.perform(get("/api/inspections/" + id).header("Authorization", token("FIELD_AGENT", "org-a")))
                    .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
            assertNoResourceDetails(body);
        }
        mvc.perform(get("/api/inspections/session-a").header("Authorization", token("FIELD_AGENT", "org-a")))
                .andExpect(status().isOk()).andExpect(jsonPath("status").value("PROCESSING"));
        verify(sessions, never()).findBySessionId(anyString());
    }

    @Test void mismatchedJwtOrganizationCannotOverrideTenantThroughQueryOrHeader() throws Exception {
        String body = mvc.perform(get("/api/inspections/session-a").param("orgId", "org-a")
                .header("X-Tenant-ID", "org-a").header("Authorization", token("ADMIN", "org-b")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertNoResourceDetails(body);
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void serviceCannotReadForeignSession() {
        authenticate("ADMIN");TenantContext.setTenantId("org-b");
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.getSessionById("session-a")).getStatusCode().value());
        verify(sessions).findBySessionIdAndContextOrgId("session-a", "org-b");
        verify(sessions, never()).findBySessionId(anyString());
    }

    @Test void snapshotSessionDoesNotDependOnCurrentPlanogramOrStoreName() {
        InspectionSnapshot snapshot = new InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");snapshot.setCapturedAt(java.time.Instant.now());
        snapshot.setStoreId("store-sensitive");snapshot.setStoreName("Store at inspection time");
        snapshot.setPlanogramId("planogram-sensitive");snapshot.setPlanogramName("Planogram at inspection time");
        snapshot.setProducts(List.of());session.setInspectionSnapshot(snapshot);
        when(planograms.findByPlanogramIdAndStoreOrgId(anyString(), anyString())).thenReturn(Optional.empty());
        Store renamed = new Store();renamed.setStoreId("store-sensitive");renamed.setOrgId("org-a");
        renamed.setStoreName("Current renamed store");
        when(stores.findByStoreIdAndOrgId("store-sensitive", "org-a")).thenReturn(Optional.of(renamed));
        authenticate("ADMIN");

        assertSame(session, service.getSessionById("session-a"));
        assertEquals("Store at inspection time", session.getInspectionSnapshot().getStoreName());
        assertEquals("Planogram at inspection time", session.getInspectionSnapshot().getPlanogramName());
        verify(planograms, never()).findByPlanogramIdAndStoreOrgId(anyString(), anyString());
        verify(storeAccess).assertCanAccessStore(renamed);
    }

    @Test void changedOrMissingStoreOwnershipDeniesEvenCreatorAndAdmin() throws Exception {
        when(stores.findByStoreIdAndOrgId("store-sensitive", "org-a")).thenReturn(Optional.empty());
        for (String role : List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER")) {
            session.getContext().setUserId(role);
            mvc.perform(get("/api/inspections/session-a").header("Authorization", token(role, "org-a")))
                    .andExpect(status().isNotFound());
        }
    }

    @Test void nonexistentStoreCannotExposeSession() throws Exception {
        when(stores.findByStoreIdAndOrgId("store-sensitive", "org-a")).thenReturn(Optional.empty());inaccessible();
    }

    @Test void missingOrForeignPlanogramCannotExposeSession() throws Exception {
        when(planograms.findByPlanogramIdAndStoreOrgId("planogram-sensitive", "org-a")).thenReturn(Optional.empty());inaccessible();
    }

    @Test void mismatchedStoreCannotExposeSession() throws Exception {
        planogram.setStoreId("other-store");inaccessible();
    }

    @Test void inconsistentReturnedPlanogramOrganizationCannotExposeSession() throws Exception {
        planogram.getStore().setOrgId("org-b");inaccessible();
    }

    @Test void incompleteOrForeignSessionContextCannotExposeSession() throws Exception {
        session.getContext().setOrgId("org-b");inaccessible();
        session.getContext().setOrgId("org-a");session.getContext().setPlanogramId(null);inaccessible();
        session.setContext(null);inaccessible();
    }

    @ParameterizedTest @ValueSource(strings = {"PENDING", "PROCESSING", "COMPLETED", "FAILED"})
    void allowedPollingAndResultsPreserveStatusesAndManagedMedia(String state) throws Exception {
        session.setStatus(state);
        mvc.perform(get("/api/inspections/session-a").header("Authorization", token("FIELD_AGENT", "org-a")))
                .andExpect(status().isOk()).andExpect(jsonPath("status").value(state))
                .andExpect(jsonPath("mediaAsset.originalImageUrl").value(session.getMediaAsset().getOriginalImageUrl()));
        verify(sessions, never()).save(any());
    }

    @Test void workerAuthorityCannotBypassBrowserReadPolicy() {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new AiWorkerAuthenticationToken("fixture-worker"));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.getSessionById("session-a")).getStatusCode().value());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void historyEndpointUsesTheSameBrowserRoleAndStorePolicy() throws Exception {
        mvc.perform(get("/api/inspections").header("Authorization", token("FIELD_AGENT", "org-a")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("totalElements").value(1))
                .andExpect(jsonPath("content[0].sessionId").value("session-a"))
                .andExpect(jsonPath("content[0].storeId").value("store-sensitive"))
                .andExpect(jsonPath("content[0].blockComplianceScore").doesNotExist());
        verify(sessions).findHistory("org-a", List.of("store-sensitive"), null, null, null,
                null, null, 0, 20);

        mvc.perform(get("/api/inspections").header("Authorization", token("TRIAL_USER", "org-a")))
                .andExpect(status().isForbidden());
    }
}
