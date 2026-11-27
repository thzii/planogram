package com.planogram.planogrambackend.dashboard;

import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.*;
import com.planogram.planogrambackend.dashboard.controller.DashboardController;
import com.planogram.planogrambackend.dashboard.dto.DashboardOverviewResponse;
import com.planogram.planogrambackend.dashboard.service.DashboardService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DashboardSecurityHttpTest {

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;
    private DashboardService dashboardService;

    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class Config {
        @Bean JwtUtil jwtUtil() { return new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 60000); }
        @Bean UserDetailsService users() {
            return name -> new User(name, "unused", List.of(new SimpleGrantedAuthority("ROLE_" + name)));
        }
        @Bean UserRepository userRepository() { return SecurityTestFixtures.userRepository(); }
        @Bean JwtAuthFilter jwtAuthFilter(JwtUtil jwt, UserDetailsService users, UserRepository repository) {
            return new JwtAuthFilter(jwt, users, repository);
        }
        @Bean DashboardService dashboardService() { return mock(DashboardService.class); }
        @Bean DashboardController dashboardController(DashboardService service) {
            return new DashboardController(service);
        }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        jwt = context.getBean(JwtUtil.class);
        dashboardService = context.getBean(DashboardService.class);
        when(dashboardService.getOverview(any(), any(), any(), anyString())).thenReturn(emptyResponse());
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach
    void cleanup() {
        context.close();
        TenantContext.clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "FIELD_AGENT", "SALES_MANAGER"})
    void operationalRolesCanReadDashboard(String role) throws Exception {
        mvc.perform(get("/api/dashboard/overview")
                        .header("Authorization", token(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("totalInspections").value(0))
                .andExpect(jsonPath("averagePlanogramComplianceScore").doesNotExist());
        verify(dashboardService).getOverview(null, null, null, "UTC");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYSTEM_ADMIN"})
    void nonOperationalRolesCannotReadDashboard(String role) throws Exception {
        int status = "SYSTEM_ADMIN".equals(role) ? 401 : 403;
        mvc.perform(get("/api/dashboard/overview")
                        .header("Authorization", token(role)))
                .andExpect(status().is(status));
        verifyNoInteractions(dashboardService);
    }

    @Test
    void missingJwtIsUnauthorized() throws Exception {
        mvc.perform(get("/api/dashboard/overview")).andExpect(status().isUnauthorized());
        verifyNoInteractions(dashboardService);
    }

    private String token(String role) {
        return "Bearer " + jwt.generateToken(role, "org-a", role);
    }

    private DashboardOverviewResponse emptyResponse() {
        Instant now = Instant.parse("2026-10-12T00:00:00Z");
        return new DashboardOverviewResponse(now.minusSeconds(86400), now, "UTC", null,
                0, 0, 0, 0, 0, null, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of());
    }
}
