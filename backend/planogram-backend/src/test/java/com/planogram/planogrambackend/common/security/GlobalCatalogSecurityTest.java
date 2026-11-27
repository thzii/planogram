package com.planogram.planogrambackend.common.security;

import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.brand.controller.BrandController;
import com.planogram.planogrambackend.brand.service.BrandService;
import com.planogram.planogrambackend.category.controller.CategoryController;
import com.planogram.planogrambackend.category.service.CategoryService;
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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalCatalogSecurityTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;
    private BrandService brands;
    private CategoryService categories;

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, com.planogram.planogrambackend.common.compatibility.RetiredCatalogController.class})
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

        @Bean BrandService brands() {
            return mock(BrandService.class);
        }

        @Bean CategoryService categories() {
            return mock(CategoryService.class);
        }

        @Bean BrandController brandController(BrandService service) {
            return new BrandController(service);
        }

        @Bean CategoryController categoryController(CategoryService service) {
            return new CategoryController(service);
        }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        jwt = context.getBean(JwtUtil.class);
        brands = context.getBean(BrandService.class);
        categories = context.getBean(CategoryService.class);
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
    void organizationUsersCanReadGlobalCatalog() throws Exception {
        for (String role : List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER")) {
            mvc.perform(get("/api/brands").header("Authorization", token(role))).andExpect(status().isOk());
            mvc.perform(get("/api/categories").header("Authorization", token(role))).andExpect(status().isOk());
        }
    }

    @Test
    void onlySystemAdminCanMutateGlobalCatalog() throws Exception {
        String body = "{\"brandName\":\"Fixture\",\"categoryName\":\"Fixture\"}";
        mvc.perform(post("/api/brands").header("Authorization", token("SYSTEM_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(put("/api/categories/category").header("Authorization", token("SYSTEM_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());

        mvc.perform(post("/api/brands").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(put("/api/categories/category").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
    }

    @Test
    void fieldAgentCanReadButCannotMutateGlobalCatalog() throws Exception {
        mvc.perform(get("/api/brands").header("Authorization", token("FIELD_AGENT")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/categories").header("Authorization", token("FIELD_AGENT"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/categories/category/subcategories")
                .header("Authorization", token("FIELD_AGENT"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(categories);
    }
    @Test
    void retiredCatalogEndpointsKeepGoneAndRoleBoundaries() throws Exception {
        mvc.perform(get("/api/competitor-products").header("Authorization", token("ADMIN")))
                .andExpect(status().isGone());
        mvc.perform(post("/api/competitor-products").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/competitor-products").header("Authorization", token("SYSTEM_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isGone());
        mvc.perform(post("/api/categories/category/subcategories").header("Authorization", token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isGone());
    }
}
