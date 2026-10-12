package com.planogram.planogrambackend.common.security;

import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.store.controller.StoreController;
import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.service.StoreService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StoreMutationSecurityTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;
    private StoreService stores;

    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class Config {
        @Bean JwtUtil jwtUtil() {
            return new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 60000);
        }

        @Bean UserDetailsService users() {
            return name -> new User(name, "unused", List.of(new SimpleGrantedAuthority(
                    "ROLE_" + name.substring("fixture-".length()))));
        }

        @Bean UserRepository userRepository() {
            return SecurityTestFixtures.userRepository();
        }

        @Bean JwtAuthFilter jwtAuthFilter(JwtUtil jwt, UserDetailsService users, UserRepository repository) {
            return new JwtAuthFilter(jwt, users, repository);
        }

        @Bean StoreService stores() {
            return mock(StoreService.class);
        }

        @Bean StoreController storeController(StoreService service) {
            return new StoreController(service);
        }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        jwt = context.getBean(JwtUtil.class);
        stores = context.getBean(StoreService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach
    void cleanup() {
        context.close();
        SecurityContextHolder.clearContext();
    }

    private String token(String role) {
        String orgId = "SYSTEM_ADMIN".equals(role) ? null : "org-a";
        return "Bearer " + jwt.generateToken("fixture-" + role, orgId, role);
    }

    @Test
    void organizationAdminCanCreateAndUpdateTenantStores() throws Exception {
        String body = "{\"storeCode\":\"S-01\",\"storeName\":\"Fixture\"}";

        mvc.perform(post("/api/stores").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(put("/api/stores/store-a").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());

        verify(stores).createStore(any(StoreRequest.class));
        verify(stores).updateStore(org.mockito.ArgumentMatchers.eq("store-a"), any(StoreRequest.class));
    }

    @Test
    void invalidCanonicalStoreRequestIsRejectedBeforeServiceMutation() throws Exception {
        String body = "{\"storeName\":\"   \",\"gpsLat\":91}";

        mvc.perform(post("/api/stores").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());

        verifyNoMoreInteractions(stores);
    }

    @Test
    void systemAdminHasGlobalReadButNoImplicitTenantMutation() throws Exception {
        String body = "{\"storeCode\":\"S-01\",\"storeName\":\"Fixture\"}";

        mvc.perform(get("/api/stores/all").header("Authorization", token("SYSTEM_ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/stores").header("Authorization", token("SYSTEM_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(put("/api/stores/store-a").header("Authorization", token("SYSTEM_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());

        verify(stores).getAllStores();
        verifyNoMoreInteractions(stores);
    }

    @Test
    void organizationAdminCannotUseGlobalStoreRead() throws Exception {
        mvc.perform(get("/api/stores/all").header("Authorization", token("ADMIN")))
                .andExpect(status().isForbidden());

        verifyNoMoreInteractions(stores);
    }
}
