package com.planogram.planogrambackend.common.security;

import com.planogram.planogrambackend.auth.controller.UserController;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.service.UserService;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.organization.controller.OrganizationAdminController;
import com.planogram.planogrambackend.organization.service.OrganizationAdminService;
import com.planogram.planogrambackend.planogram.controller.PlanogramController;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.product.controller.ProductController;
import com.planogram.planogrambackend.product.service.ProductService;
import com.planogram.planogrambackend.store.controller.StoreController;
import com.planogram.planogrambackend.store.service.StoreService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PaginationSecurityHttpTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, ProductController.class, StoreController.class,
            PlanogramController.class, UserController.class, OrganizationAdminController.class})
    static class Config {
        @Bean JwtUtil jwtUtil() { return new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 60000); }
        @Bean UserDetailsService identities() {
            return name -> new User(name, "unused", List.of(new SimpleGrantedAuthority(
                    "ROLE_" + name.substring("fixture-".length()))));
        }
        @Bean UserRepository userRepository() { return SecurityTestFixtures.userRepository(); }
        @Bean JwtAuthFilter jwtAuthFilter(JwtUtil jwt, UserDetailsService identities, UserRepository users) {
            return new JwtAuthFilter(jwt, identities, users);
        }
        @Bean ProductService products() { return mock(ProductService.class); }
        @Bean StoreService stores() { return mock(StoreService.class); }
        @Bean PlanogramService planograms() { return mock(PlanogramService.class); }
        @Bean UserService users() { return mock(UserService.class); }
        @Bean OrganizationAdminService organizations() { return mock(OrganizationAdminService.class); }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        jwt = context.getBean(JwtUtil.class);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach
    void cleanup() {
        context.close();
        SecurityContextHolder.clearContext();
        TenantContext.clear();
    }

    private String token(String role) {
        return "Bearer " + jwt.generateToken("fixture-" + role,
                role.equals("SYSTEM_ADMIN") ? null : "org-a", role);
    }

    @Test
    void eachModuleOwnsItsPageRouteAndBindsTheSharedContract() throws Exception {
        ProductService products = context.getBean(ProductService.class);
        when(products.getProductsPage(any())).thenReturn(new PageResponse<>(List.of(), 2, 10, 0, 0, false, true));
        mvc.perform(get("/api/products/page").header("Authorization", token("ADMIN"))
                        .param("page", "2").param("size", "10").param("search", "coffee").param("sort", "name"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.content").isArray());
        verify(products).getProductsPage(argThat(query -> query.getPage() == 2 && query.getSize() == 10
                && query.getSearch().equals("coffee") && query.getSort().equals("name")));

        mvc.perform(get("/api/stores/page").header("Authorization", token("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/api/planograms/page").param("storeId", "store-a")
                .header("Authorization", token("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/api/users/page").header("Authorization", token("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/api/system/organizations/page").header("Authorization", token("SYSTEM_ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/system/organization-registrations/page").header("Authorization", token("SYSTEM_ADMIN")))
                .andExpect(status().isOk());
        verify(context.getBean(StoreService.class)).getStoresPage(any(StatusPageQuery.class));
        verify(context.getBean(PlanogramService.class)).getPlanogramsPage(argThat(query -> query.getStoreId().equals("store-a")));
        verify(context.getBean(UserService.class)).getUsersPage(any(StatusPageQuery.class));
        verify(context.getBean(OrganizationAdminService.class)).organizationsPage(any(StatusPageQuery.class));
        verify(context.getBean(OrganizationAdminService.class)).registrationsPage(any(StatusPageQuery.class));
    }

    @Test
    void operationalListsAllowOnlyOperationalRoles() throws Exception {
        for (String route : List.of("products", "stores", "planograms")) {
            for (String role : List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER")) {
                mvc.perform(get("/api/" + route + "/page").header("Authorization", token(role)))
                        .andExpect(status().isOk());
            }
            for (String role : List.of("SYSTEM_ADMIN")) {
                mvc.perform(get("/api/" + route + "/page").header("Authorization", token(role)))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void administrationListsRejectOtherRolesBeforeCallingServices() throws Exception {
        for (String role : List.of("FIELD_AGENT", "SALES_MANAGER", "SYSTEM_ADMIN")) {
            mvc.perform(get("/api/users/page").header("Authorization", token(role))).andExpect(status().isForbidden());
        }
        for (String role : List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER")) {
            for (String route : List.of("organizations", "organization-registrations")) {
                mvc.perform(get("/api/system/" + route + "/page").header("Authorization", token(role)))
                        .andExpect(status().isForbidden());
            }
        }
        verifyNoInteractions(context.getBean(UserService.class), context.getBean(OrganizationAdminService.class));
    }

    @Test
    void anonymousRequestsCannotReadAnyManagementPage() throws Exception {
        for (String route : List.of("products", "stores", "planograms", "users", "system/organizations", "system/organization-registrations")) {
            mvc.perform(get("/api/" + route + "/page")).andExpect(status().isUnauthorized());
        }
    }
}
