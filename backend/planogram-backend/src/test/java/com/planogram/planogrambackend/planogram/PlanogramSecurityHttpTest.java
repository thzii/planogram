package com.planogram.planogrambackend.planogram;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.*;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.planogram.controller.PlanogramController;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlanogramSecurityHttpTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private PlanogramService service;
    private JwtUtil jwt;

    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class TestConfig {
        @Bean JwtUtil jwtUtil() { return new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 60000); }
        @Bean UserDetailsService userDetailsService() {
            return username -> new User(username, "unused-test-password",
                    List.of(new SimpleGrantedAuthority("ROLE_" + username.substring("fixture-".length()))));
        }
        @Bean UserRepository userRepository() { return SecurityTestFixtures.userRepository(); }
        @Bean JwtAuthFilter jwtAuthFilter(JwtUtil jwt, UserDetailsService users, UserRepository repository) {
            return new JwtAuthFilter(jwt, users, repository);
        }
        @Bean PlanogramService planogramService() { return mock(PlanogramService.class); }
        @Bean PlanogramController planogramController(PlanogramService service) { return new PlanogramController(service); }
    }

    @BeforeEach void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(TestConfig.class);
        context.refresh();
        service = context.getBean(PlanogramService.class);
        jwt = context.getBean(JwtUtil.class);
        PlanogramResponse response = new PlanogramResponse();
        response.setPlanogramId("fixture-planogram");
        when(service.createPlanogram(any())).thenReturn(response);
        when(service.updatePlanogram(anyString(), any())).thenReturn(response);
        when(service.duplicatePlanogram(anyString(), any())).thenReturn(response);
        when(service.updateStatus(anyString(), anyString())).thenReturn(response);
        when(service.getPlanograms(any(), any(), any())).thenReturn(List.of(response));
        when(service.getAllPlanograms()).thenReturn(List.of(response));
        when(service.getPlanogramById(anyString())).thenReturn(response);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach void cleanup() {
        context.close();
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequestBuilder mutation(boolean update) {
        return (update ? put("/api/planograms/fixture-planogram") : post("/api/planograms"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"storeId\":\"fixture-store\",\"code\":\"fixture-code\",\"name\":\"Fixture\",\"status\":\"DRAFT\",\"layout\":{\"rows\":1,\"columns\":1},\"products\":[]}");
    }

    private String bearer(String role) { return "Bearer " + jwt.generateToken("fixture-" + role, "org-a", role); }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SYSTEM_ADMIN", "FIELD_AGENT", "SALES_MANAGER"})
    void postAndPutAllowOnlyOrganizationAdminAndSalesManagerWithRealJwtFilter(String role) throws Exception {
        boolean allowed = List.of("ADMIN", "SALES_MANAGER").contains(role);
        int expected = allowed ? 200 : ("SYSTEM_ADMIN".equals(role) ? 401 : 403);
        mvc.perform(mutation(false).header("Authorization", bearer(role))).andExpect(status().is(expected));
        mvc.perform(mutation(true).header("Authorization", bearer(role))).andExpect(status().is(expected));
        if (!allowed) {
            verify(service, never()).createPlanogram(any());
            verify(service, never()).updatePlanogram(anyString(), any());
        }
        Assertions.assertEquals(TenantContext.DEFAULT_TENANT, TenantContext.getTenantId());
    }

    @Test void missingJwtReturns401ForBothMutations() throws Exception {
        mvc.perform(mutation(false)).andExpect(status().isUnauthorized());
        mvc.perform(mutation(true)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void invalidJwtReturns401ForBothMutations() throws Exception {
        mvc.perform(mutation(false).header("Authorization", "Bearer invalid-test-token")).andExpect(status().isUnauthorized());
        mvc.perform(mutation(true).header("Authorization", "Bearer invalid-test-token")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void anonymousReadsReturnStandardizedUnauthenticatedResponse() throws Exception {
        mvc.perform(get("/api/planograms")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(service);
    }

    @Test void adminClaimCannotOverrideCurrentUserAuthority() throws Exception {
        String token = jwt.generateToken("fixture-FIELD_AGENT", "org-a", "ADMIN");
        mvc.perform(mutation(false).header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        mvc.perform(mutation(true).header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void retiredTrialClaimIsRejectedForAnExistingUser() throws Exception {
        String token = jwt.generateToken("fixture-FIELD_AGENT", "org-a", "TRIAL_USER");
        mvc.perform(get("/api/planograms").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void systemAdminWithoutTenantCannotUsePlanogramEndpoints() throws Exception {
        String token = "Bearer " + jwt.generateToken(
                "fixture-SYSTEM_ADMIN", null, "SYSTEM_ADMIN");
        mvc.perform(get("/api/planograms").header("Authorization", token))
                .andExpect(status().isForbidden());
        mvc.perform(mutation(false).header("Authorization", token))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SYSTEM_ADMIN", "FIELD_AGENT", "SALES_MANAGER"})
    void readsRequireAnOrganizationRoleCoveredByStorePolicy(String role) throws Exception {
        int expected = List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER").contains(role)
                ? 200 : ("SYSTEM_ADMIN".equals(role) ? 401 : 403);
        mvc.perform(get("/api/planograms").header("Authorization", bearer(role))).andExpect(status().is(expected));
        mvc.perform(get("/api/planograms/fixture-planogram").header("Authorization", bearer(role)))
                .andExpect(status().is(expected));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "FIELD_AGENT", "SALES_MANAGER"})
    void lifecycleMutationsAreAdminOnly(String role) throws Exception {
        int expected = "ADMIN".equals(role) ? 200 : 403;
        mvc.perform(post("/api/planograms/fixture-planogram/duplicate")
                        .header("Authorization", bearer(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"COPY\",\"name\":\"Copy\"}"))
                .andExpect(status().is(expected));
        mvc.perform(patch("/api/planograms/fixture-planogram/status")
                        .header("Authorization", bearer(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().is(expected));
    }
}
