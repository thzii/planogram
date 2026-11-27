package com.planogram.planogrambackend.media;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.security.*;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.media.controller.MinioController;
import com.planogram.planogrambackend.media.enums.MediaPurpose;
import com.planogram.planogrambackend.media.mapper.MediaMapper;
import com.planogram.planogrambackend.media.service.*;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.service.ProductReferenceImagePolicy;
import io.minio.*;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.mock.web.*;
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

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real security/controller/storage-service boundary; mocked MinIO, no application startup. */
class MediaSecurityTest {
    private static final String ID = "11111111-1111-4111-8111-111111111111.png";
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;
    private MinioClient storage;
    private MinioService service;
    private byte[] png;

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
        @Bean MinioClient storage() { return mock(MinioClient.class); }
        @Bean MinioService service(MinioClient client) { return new MinioServiceImpl(client, "legacy-test", "private-test"); }
        @Bean MinioController controller(MinioService service) {
            return new MinioController(service, Mappers.getMapper(MediaMapper.class));
        }
    }

    @BeforeEach void setup() throws Exception {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);context.refresh();
        jwt = context.getBean(JwtUtil.class); storage = context.getBean(MinioClient.class);
        service = context.getBean(MinioService.class);
        when(storage.bucketExists(any())).thenReturn(true);
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        png = output.toByteArray();
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(response.readNBytes(anyInt())).thenReturn(png);
        when(storage.getObject(any())).thenReturn(response);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach void cleanup() { context.close();TenantContext.clear();SecurityContextHolder.clearContext(); }
    private String jwt(String role, String org) { return "Bearer " + jwt.generateToken(role, org, role); }
    private MockMultipartFile file(String name, String mime, byte[] bytes) { return new MockMultipartFile("file", name, mime, bytes); }
    private String url(String org, String folder) { return MediaAccess.PREFIX + org + "/" + folder + "/" + ID; }

    @Test void anonymousUploadAndReadReturn401() throws Exception {
        mvc.perform(multipart("/api/media/upload").file(file("a.png", "image/png", png)).param("purpose", "INSPECTION_IMAGE"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(url("org-a", "inspections"))).andExpect(status().isUnauthorized());
        verify(storage, never()).putObject(any()); verify(storage, never()).getObject(any());
    }

    @ParameterizedTest @ValueSource(strings = {"ADMIN", "FIELD_AGENT", "SALES_MANAGER", "SYSTEM_ADMIN"})
    void uploadRoleAndPurposeBoundaries(String role) throws Exception {
        boolean inspector = List.of("ADMIN", "FIELD_AGENT", "SALES_MANAGER").contains(role);
        int inspectionStatus = inspector ? 200 : ("SYSTEM_ADMIN".equals(role) ? 401 : 403);
        mvc.perform(multipart("/api/media/upload").file(file("a.png", "image/png", png)).param("purpose", "INSPECTION_IMAGE")
                .header("Authorization", jwt(role, "org-a"))).andExpect(status().is(inspectionStatus));
        int productStatus = "ADMIN".equals(role) ? 200 : ("SYSTEM_ADMIN".equals(role) ? 401 : 403);
        mvc.perform(multipart("/api/media/upload").file(file("a.png", "image/png", png)).param("purpose", "PRODUCT_REFERENCE")
                .header("Authorization", jwt(role, "org-a"))).andExpect(status().is(productStatus));
    }

    @Test void uploadDerivesTenantAndIgnoresClientFilenameBucketAndObjectKey() throws Exception {
        mvc.perform(multipart("/api/media/upload").file(file("../../evil.svg", "image/png", png)).param("purpose", "INSPECTION_IMAGE")
                .param("orgId", "org-b").param("bucket", "legacy-test").param("objectName", "../escape")
                .header("Authorization", jwt("ADMIN", "org-a"))).andExpect(status().isOk())
                .andExpect(jsonPath("fileUrl").value(org.hamcrest.Matchers.startsWith(MediaAccess.PREFIX + "org-a/inspections/")));
        var args = ArgumentCaptor.forClass(PutObjectArgs.class);verify(storage).putObject(args.capture());
        assertEquals("private-test", args.getValue().bucket());
        assertTrue(args.getValue().object().startsWith("organizations/org-a/inspections/"));
        assertTrue(args.getValue().object().endsWith(".png"));
        assertFalse(args.getValue().object().contains(".."));
        verify(storage, never()).setBucketPolicy(any());
    }

    @Test void malformedImageAndInvalidMimeAreRejected() throws Exception {
        for (var image : List.of(file("a.png", "text/plain", png), file("a.png", "image/*", png),
                file("a.png", "image/png", new byte[]{1, 2, 3}), file("a.svg", "image/svg+xml", "<svg/>".getBytes()))) {
            mvc.perform(multipart("/api/media/upload").file(image).param("purpose", "INSPECTION_IMAGE")
                    .header("Authorization", jwt("ADMIN", "org-a"))).andExpect(status().isUnsupportedMediaType());
        }
        verify(storage, never()).putObject(any());
    }

    @ParameterizedTest @ValueSource(strings = {"INSPECTION_IMAGE", "PRODUCT_REFERENCE"})
    void validImageAboveTheOldOneMiBLimitCanBeUploadedAndRead(String purpose) throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_RGB), "bmp", output);
        byte[] bytes = output.toByteArray();
        assertTrue(bytes.length > 1024 * 1024);
        mvc.perform(multipart("/api/media/upload").file(file("shelf.bmp", "image/bmp", bytes))
                .param("purpose", purpose).header("Authorization", jwt("ADMIN", "org-a")))
                .andExpect(status().isOk());
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(response.readNBytes(anyInt())).thenReturn(bytes);
        when(storage.getObject(any())).thenReturn(response);
        String folder = "INSPECTION_IMAGE".equals(purpose) ? "inspections" : "products";
        mvc.perform(get(url("org-a", folder)).header("Authorization", jwt("ADMIN", "org-a")))
                .andExpect(status().isOk()).andExpect(content().bytes(bytes));
    }

    @Test void oversizedImageIsRejectedBeforeStorage() throws Exception {
        mvc.perform(multipart("/api/media/upload").file(file("large.png", "image/png", new byte[(int) MinioServiceImpl.MAX_BYTES + 1]))
                .param("purpose", "INSPECTION_IMAGE").header("Authorization", jwt("ADMIN", "org-a")))
                .andExpect(status().isPayloadTooLarge());
        verify(storage, never()).putObject(any());
    }

    @ParameterizedTest @ValueSource(strings = {"products", "inspections"})
    void tenantOwnReadSucceedsAndCrossTenantReadIsDenied(String folder) throws Exception {
        mvc.perform(get(url("org-a", folder)).header("Authorization", jwt("FIELD_AGENT", "org-a")))
                .andExpect(status().isOk()).andExpect(content().bytes(png)).andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(get(url("org-b", folder)).header("Authorization", jwt("FIELD_AGENT", "org-a")))
                .andExpect(status().isForbidden());
        var args = ArgumentCaptor.forClass(GetObjectArgs.class);verify(storage).getObject(args.capture());
        assertEquals("private-test", args.getValue().bucket());
        assertEquals("organizations/org-a/" + folder + "/" + ID, args.getValue().object());
    }

    @Test void arbitraryIdentifiersAndFoldersCannotReachStorage() throws Exception {
        mvc.perform(get(MediaAccess.PREFIX + "org-a/products/not-a-generated-id.png").header("Authorization", jwt("ADMIN", "org-a")))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url("org-a", "other-bucket")).header("Authorization", jwt("ADMIN", "org-a")))
                .andExpect(status().isBadRequest());
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("u", null, List.of()));
        assertThrows(ResponseStatusException.class, () -> service.readFile("org-a", "products", "../secret"));
        verify(storage, never()).getObject(any());
    }

    @Test void privateBucketWithPolicyFailsClosedWithoutChangingIt() throws Exception {
        when(storage.getBucketPolicy(any())).thenReturn("{\"Statement\":[]}");
        mvc.perform(get(url("org-a", "products")).header("Authorization", jwt("ADMIN", "org-a")))
                .andExpect(status().isServiceUnavailable());
        verify(storage, never()).setBucketPolicy(any());verify(storage, never()).getObject(any());
    }

    @Test void missingPrivateBucketIsCreatedWithoutPolicyAndLegacyBucketIsRejected() throws Exception {
        when(storage.bucketExists(any())).thenReturn(false);
        mvc.perform(multipart("/api/media/upload").file(file("a.png", "image/png", png)).param("purpose", "INSPECTION_IMAGE")
                .header("Authorization", jwt("ADMIN", "org-a"))).andExpect(status().isOk());
        var args = ArgumentCaptor.forClass(MakeBucketArgs.class);verify(storage).makeBucket(args.capture());
        assertEquals("private-test", args.getValue().bucket());
        verify(storage, never()).setBucketPolicy(any());
        assertThrows(IllegalArgumentException.class, () -> new MinioServiceImpl(storage, "legacy-test", "legacy-test"));
    }

    @Test void managedProductReferenceCannotBindForeignOrganizationMedia() {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("u", null, List.of()));
        ProductRequest request = new ProductRequest();request.setReferenceImageUrl(url("org-b", "products"));
        assertThrows(ResponseStatusException.class, () -> ProductReferenceImagePolicy.normalizeAndValidate(request));
        request.setReferenceImageUrl(url("org-a", "products"));
        assertEquals(List.of(url("org-a", "products")), ProductReferenceImagePolicy.normalizeAndValidate(request));
        assertThrows(ResponseStatusException.class, () -> MediaAccess.requireOwnedUrl(url("org-b", "inspections")));
    }

    @Test void cleanupDeletesOnlyAnOwnedValidatedObjectKey() throws Exception {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("u", null, List.of()));
        String key = "organizations/org-a/products/" + ID;

        service.deleteFile(key);

        var args = ArgumentCaptor.forClass(RemoveObjectArgs.class);
        verify(storage).removeObject(args.capture());
        assertEquals("private-test", args.getValue().bucket());
        assertEquals(key, args.getValue().object());
        assertThrows(ResponseStatusException.class,
                () -> service.deleteFile("organizations/org-b/products/" + ID));
    }
}
