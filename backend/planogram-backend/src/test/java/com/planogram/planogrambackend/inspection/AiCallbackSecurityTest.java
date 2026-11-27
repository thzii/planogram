package com.planogram.planogrambackend.inspection;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import com.planogram.planogrambackend.common.error.GlobalExceptionHandler;
import com.planogram.planogrambackend.common.security.*;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.inspection.controller.InspectionController;
import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.document.embedded.SessionContext;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.mapper.InspectionMapper;
import com.planogram.planogrambackend.inspection.repository.AnalysisSessionRepository;
import com.planogram.planogrambackend.inspection.service.*;
import com.planogram.planogrambackend.planogram.dto.response.PlanogramResponse;
import com.planogram.planogrambackend.planogram.service.PlanogramService;
import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.repository.StoreRepository;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.springframework.context.annotation.*;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real security chain, controller and service; no Boot startup or external services. */
class AiCallbackSecurityTest {
    private static final String SECRET = "fixture-only-worker-secret-not-for-runtime";
    private static final String COMPLETED = """
            {"sessionId":"session","status":"COMPLETED","aiModelVersion":"fixture-model",
             "processingTimeMs":123,"totalComplianceScore":50.0,"recognitionScore":90.0,
             "complianceResult":{"modelVersion":"quantity-presence-v1","quantityScore":50.0},
             "detectedObjects":[],"mediaAsset":{"imageWidth":640,"imageHeight":480}}
            """;
    private static final String BLOCK_COMPLETED = """
            {"sessionId":"session","status":"COMPLETED","aiModelVersion":"fixture-block-model",
             "processingTimeMs":123,"totalComplianceScore":100.0,"recognitionScore":90.0,
             "complianceResult":{"modelVersion":"block-compliance-v2","comparatorVersion":"2.0.0",
              "scoreScope":"BLOCK_PLACEMENT","blockComplianceStatus":"AVAILABLE",
              "blockComplianceScore":100.0,"evaluationLimitations":[],
              "expectedBlocks":[{"expectedBlockId":"expected-1","planogramProductId":"pp-1",
               "productId":"product-1","expectedRow":1,"expectedOrder":1,"expectedQuantity":2,
               "status":"CORRECT","matchedObservedBlockId":"observed-1-1","evaluable":true}],
              "observedBlocks":[{"observedBlockId":"observed-1-1","productId":"product-1",
               "observedRow":1,"inferredGroupIndex":1,"observedOrder":1,"actualQuantity":2,
               "objectIds":["object-1","object-2"],"boundingBoxes":[{"x":1,"y":2,"w":3,"h":4}],
               "status":"CORRECT","matchedExpectedBlockId":"expected-1"}],
              "matchedBlocks":[{"expectedBlockId":"expected-1","observedBlockId":"observed-1-1",
               "productId":"product-1","expectedRow":1,"expectedOrder":1,"observedRow":1,
               "observedOrder":1,"status":"CORRECT"}]},"detectedObjects":[]}
            """;
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private JwtUtil jwt;
    private AnalysisSessionRepository sessions;
    private PlanogramService planograms;
    private StoreRepository stores;
    private AnalysisSession session;

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, GlobalExceptionHandler.class})
    static class TestConfig {
        @Bean JwtUtil jwtUtil() { return new JwtUtil("fixture-only-signing-key-for-tests-32bytes", 60000); }
        @Bean UserDetailsService userDetailsService() {
            return name -> new User(name, "unused-test-password",
                    List.of(new SimpleGrantedAuthority("ROLE_" + name.substring("fixture-".length()))));
        }
        @Bean UserRepository userRepository() { return SecurityTestFixtures.userRepository(); }
        @Bean JwtAuthFilter jwtAuthFilter(JwtUtil jwt, UserDetailsService users, UserRepository repository) {
            return new JwtAuthFilter(jwt, users, repository);
        }
        @Bean AnalysisSessionRepository sessions() { return mock(AnalysisSessionRepository.class); }
        @Bean PlanogramService planograms() { return mock(PlanogramService.class); }
        @Bean StoreRepository stores() { return mock(StoreRepository.class); }
        @Bean StoreAccessService storeAccess() { return mock(StoreAccessService.class); }
        @Bean InspectionService inspectionService(AnalysisSessionRepository sessions, PlanogramService planograms,
                                                 StoreRepository stores, StoreAccessService storeAccess) {
            return new InspectionServiceImpl(sessions, mock(InspectionProducer.class), planograms,
                    mock(com.planogram.planogrambackend.planogram.repository.PlanogramRepository.class),
                    stores, storeAccess);
        }
        @Bean InspectionController inspectionController(InspectionService service) {
            return new InspectionController(service, Mappers.getMapper(InspectionMapper.class));
        }
    }

    @BeforeEach void setup() { initialize(SECRET); }

    private void initialize(String secret) {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("fixture",
                Map.of("AI_CALLBACK_SECRET", secret)));
        context.register(TestConfig.class);
        context.refresh();
        jwt = context.getBean(JwtUtil.class);
        sessions = context.getBean(AnalysisSessionRepository.class);
        planograms = context.getBean(PlanogramService.class);
        stores = context.getBean(StoreRepository.class);
        session = new AnalysisSession();
        session.setSessionId("session");
        session.setStatus("PENDING");
        session.setContext(new SessionContext("org-a", "user", "store", "planogram"));
        session.setMediaAsset(new com.planogram.planogrambackend.inspection.document.embedded.MediaAsset());
        when(sessions.findBySessionIdAndContextOrgId("session", "org-a")).thenReturn(Optional.of(session));
        PlanogramResponse planogram = new PlanogramResponse();
        planogram.setPlanogramId("planogram");
        planogram.setStoreId("store");
        when(planograms.getPlanogramById("planogram")).thenReturn(planogram);
        when(stores.findByStoreIdAndOrgId("store", "org-a")).thenReturn(Optional.of(new Store()));
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach void cleanup() {
        context.close();
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequestBuilder callback(String payload) {
        return post(AiCallbackAuthFilter.PATH).contentType(MediaType.APPLICATION_JSON).content(payload);
    }

    private String bearer(String role, String org) {
        return "Bearer " + jwt.generateToken("fixture-" + role, org, role);
    }

    private MockHttpServletRequestBuilder worker(String payload) {
        return callback(payload)
                .header(AiCallbackAuthFilter.HEADER, SECRET)
                .header(AiCallbackAuthFilter.ORGANIZATION_HEADER, "org-a");
    }

    @Test void missingSecretOrOrganizationFailsClosed() throws Exception {
        mvc.perform(callback(COMPLETED)).andExpect(status().isForbidden());
        mvc.perform(callback(COMPLETED).header(AiCallbackAuthFilter.HEADER, SECRET))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void workerCatalogApiRequiresSecretAndOrganizationWithoutJwt() throws Exception {
        String path = "/api/ai/recognition/candidates";
        mvc.perform(get(path)).andExpect(status().isForbidden());
        mvc.perform(get(path).header("Authorization", bearer("ADMIN", "org-a")))
                .andExpect(status().isForbidden());
        mvc.perform(get(path).header(AiCallbackAuthFilter.HEADER, SECRET)
                        .header(AiCallbackAuthFilter.ORGANIZATION_HEADER, "org-a"))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SYSTEM_ADMIN", "FIELD_AGENT", "SALES_MANAGER"})
    void normalRoleJwtCannotSubmitCallback(String role) throws Exception {
        mvc.perform(callback(COMPLETED).header("Authorization", bearer(role, "org-a")))
                .andExpect(status().is("SYSTEM_ADMIN".equals(role) ? 401 : 403));
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void invalidWorkerSecretReturns401() throws Exception {
        mvc.perform(callback(COMPLETED)
                .header(AiCallbackAuthFilter.HEADER, "invalid-fixture-secret")
                .header(AiCallbackAuthFilter.ORGANIZATION_HEADER, "org-a"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void invalidJwtWithCorrectSecretReturns401() throws Exception {
        mvc.perform(callback(COMPLETED).header("Authorization", "Bearer invalid-fixture-jwt")
                .header(AiCallbackAuthFilter.HEADER, SECRET)).andExpect(status().isUnauthorized());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "short", "                                "})
    void missingOrShortBackendSecretFailsClosed(String secret) throws Exception {
        context.close();
        initialize(secret);
        mvc.perform(worker(COMPLETED)).andExpect(status().isUnauthorized());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void validWorkerPersistsCurrentPayloadAndReturnsExistingSuccess() throws Exception {
        mvc.perform(worker(COMPLETED)).andExpect(status().isOk()).andExpect(jsonPath("message").exists());
        verify(sessions).save(session);
        assertEquals("COMPLETED", session.getStatus());
        assertEquals("quantity-presence-v1", session.getComplianceResult().getModelVersion());
        assertEquals(50.0, session.getTotalComplianceScore());
        assertEquals(90.0, session.getRecognitionScore());
        assertEquals(123L, session.getProcessingTimeMs());
        assertEquals("fixture-model", session.getAiModelVersion());
        assertEquals(640, session.getMediaAsset().getImageWidth());
        assertNotNull(session.getCompletedAt());
        assertEquals(TenantContext.DEFAULT_TENANT, TenantContext.getTenantId());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private String auditPayload(String name, boolean confirmed) throws Exception {
        var snapshot = new com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot();
        snapshot.setSnapshotVersion("inspection-snapshot-v1");
        snapshot.setStoreId("store"); snapshot.setPlanogramId("planogram");
        snapshot.setCapturedAt(java.time.Instant.parse("2026-11-27T00:00:00Z"));
        snapshot.setCompliancePolicy(new com.planogram.planogrambackend.planogram.document.CompliancePolicy());
        snapshot.setCaptureEvidence(new com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot.CaptureEvidence(
                confirmed, false, "INSPECTOR_CONFIRMATION", "inspector-1", snapshot.getCapturedAt()));
        snapshot.setProducts(List.of(new com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot.ProductBlockSnapshot(
                "block-1", "product-1", "SKU-1", "PRODUCT-1", 4, 1, 1, null)));
        session.setInspectionSnapshot(snapshot);
        try (var input = getClass().getResourceAsStream("/audit-v4/" + name + ".json")) {
            return new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @Test void realWorkerAuditJsonPersistsEvidenceRulesAndPassingVerdict() throws Exception {
        mvc.perform(worker(auditPayload("pass", true))).andExpect(status().isOk());
        verify(sessions).save(session);
        var result = session.getComplianceResult();
        assertEquals("PASS", result.getDecision());
        assertFalse(result.getReviewRequired());
        assertEquals(100.0, session.getTotalComplianceScore());
        assertEquals("inspector-1", result.getCaptureEvidence().getConfirmedBy());
        assertEquals("NOT_APPLICABLE", result.getMetricResults().get("adjacency").getStatus());
        assertFalse(result.getRuleResults().isEmpty());
    }

    @Test void realWorkerFullScoreCanPersistANonCompliantVerdict() throws Exception {
        mvc.perform(worker(auditPayload("surplus", true))).andExpect(status().isOk());
        assertEquals(100.0, session.getTotalComplianceScore());
        assertEquals("FAIL", session.getComplianceResult().getDecision());
    }

    @Test void realWorkerUnconfirmedPhotoPersistsReviewWithoutAScore() throws Exception {
        mvc.perform(worker(auditPayload("review", false))).andExpect(status().isOk());
        assertNull(session.getTotalComplianceScore());
        assertEquals("REVIEW_REQUIRED", session.getComplianceResult().getDecision());
    }

    @Test void workerCannotInventInspectorConfirmation() throws Exception {
        String body = auditPayload("pass", false);
        mvc.perform(worker(body)).andExpect(status().isBadRequest());
        verify(sessions, never()).save(any());
    }

    @Test void workerCannotChangeTheFrozenExpectedFacingDenominator() throws Exception {
        String body = auditPayload("pass", true)
                .replace("\"expectedFacings\": 4", "\"expectedFacings\": 8")
                .replace("\"correctFacings\": 4", "\"correctFacings\": 8");
        mvc.perform(worker(body)).andExpect(status().isBadRequest());
        verify(sessions, never()).save(any());
    }

    @Test void inconsistentAuditDecisionOrScoreIsRejected() throws Exception {
        String body = auditPayload("pass", true);
        mvc.perform(worker(body.replace("\"decision\": \"PASS\"", "\"decision\": \"FAIL\""))).andExpect(status().isBadRequest());
        mvc.perform(worker(body.replace("\"totalComplianceScore\": 100.0", "\"totalComplianceScore\": 25.0"))).andExpect(status().isBadRequest());
        verify(sessions, never()).save(any());
    }

    @Test void validWorkerPersistsCompleteBlockSnapshot() throws Exception {
        mvc.perform(worker(BLOCK_COMPLETED)).andExpect(status().isOk());
        verify(sessions).save(session);
        var result = session.getComplianceResult();
        assertEquals("block-compliance-v2", result.getModelVersion());
        assertEquals("2.0.0", result.getComparatorVersion());
        assertEquals("expected-1", result.getExpectedBlocks().getFirst().getExpectedBlockId());
        assertEquals(2, result.getObservedBlocks().getFirst().getObjectIds().size());
        assertEquals(1.0, result.getObservedBlocks().getFirst().getBoundingBoxes().getFirst().getX());
        assertEquals("CORRECT", result.getMatchedBlocks().getFirst().getStatus());
    }

    @Test void incompleteBlockSnapshotIsRejected() throws Exception {
        String incomplete = """
                {"sessionId":"session","status":"COMPLETED",
                 "complianceResult":{"modelVersion":"block-compliance-v2"}}
                """;
        mvc.perform(worker(incomplete)).andExpect(status().isBadRequest());
        verify(sessions, never()).save(any());
    }

    @Test void processingSessionAcceptsFailureResult() throws Exception {
        session.setStatus("PROCESSING");
        mvc.perform(worker("{\"sessionId\":\"session\",\"status\":\"FAILED\",\"failureReason\":\"Image decode failed\"}"))
                .andExpect(status().isOk());
        verify(sessions).save(session);
        assertEquals("FAILED", session.getStatus());
        assertEquals("Image decode failed", session.getFailureReason());
    }

    @Test void nonexistentSessionReturns404() throws Exception {
        mvc.perform(worker(COMPLETED.replace("\"session\"", "\"missing\""))).andExpect(status().isNotFound());
        verify(sessions, never()).save(any());
        verifyNoInteractions(planograms, stores);
    }

    @Test void explicitForeignOrganizationCannotSubmitResult() throws Exception {
        mvc.perform(callback(COMPLETED)
                .header(AiCallbackAuthFilter.HEADER, SECRET)
                .header(AiCallbackAuthFilter.ORGANIZATION_HEADER, "org-b"))
                .andExpect(status().isNotFound());
        verify(sessions).findBySessionIdAndContextOrgId("session", "org-b");
        assertEquals("PENDING", session.getStatus());
    }

    @Test void serverSideContextMustMatchAuthenticatedOrganization() throws Exception {
        session.getContext().setOrgId("org-b");
        mvc.perform(worker(COMPLETED)).andExpect(status().isNotFound());
        verify(sessions, never()).save(any());
    }

    @Test void planogramOwnershipFailurePreventsPersistence() throws Exception {
        when(planograms.getPlanogramById("planogram"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Planogram not found"));
        mvc.perform(worker(COMPLETED)).andExpect(status().isNotFound());
        verify(sessions, never()).save(any());
    }

    @Test void mismatchedPlanogramStorePreventsPersistence() throws Exception {
        PlanogramResponse other = new PlanogramResponse();
        other.setStoreId("other-store");
        when(planograms.getPlanogramById("planogram")).thenReturn(other);
        mvc.perform(worker(COMPLETED)).andExpect(status().isForbidden());
        verify(sessions, never()).save(any());
        assertEquals("PENDING", session.getStatus());
    }

    @Test void revokedStoreAssignmentPreventsPersistence() throws Exception {
        when(stores.findByStoreIdAndOrgId("store", "org-a")).thenReturn(Optional.empty());
        mvc.perform(worker(COMPLETED)).andExpect(status().isForbidden());
        verify(sessions, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"COMPLETED", "FAILED"})
    void terminalSessionsAcknowledgeWithoutOverwriting(String state) throws Exception {
        session.setStatus(state);
        session.setTotalComplianceScore(25.0);
        mvc.perform(worker(COMPLETED)).andExpect(status().isOk());
        assertEquals(state, session.getStatus());
        assertEquals(25.0, session.getTotalComplianceScore());
        verify(sessions, never()).save(any());
        verifyNoInteractions(planograms, stores);
    }

    @Test void inappropriateSessionStateReturns409() throws Exception {
        session.setStatus("DRAFT");
        mvc.perform(worker(COMPLETED)).andExpect(status().isConflict());
        verify(sessions, never()).save(any());
    }

    @Test void malformedStatusAndMissingIdReturn400() throws Exception {
        mvc.perform(worker("{\"status\":\"FAILED\"}")).andExpect(status().isBadRequest());
        mvc.perform(worker(COMPLETED.replace("COMPLETED", "PENDING"))).andExpect(status().isBadRequest());
        verify(sessions, never()).save(any());
    }

    @Test void reservedTenantReturns401() throws Exception {
        mvc.perform(callback(COMPLETED)
                .header(AiCallbackAuthFilter.HEADER, SECRET)
                .header(AiCallbackAuthFilter.ORGANIZATION_HEADER, TenantContext.DEFAULT_TENANT))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void ordinaryAuthenticationCannotBypassServiceGuard() {
        TenantContext.setTenantId("org-a");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "fixture", null, List.of(new SimpleGrantedAuthority(AiWorkerAuthenticationToken.AUTHORITY))));
        AiResultRequest request = new AiResultRequest();
        request.setSessionId("session");
        var service = context.getBean(InspectionService.class);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.updateSessionWithAiResult(request)).getStatusCode());
        SecurityContextHolder.clearContext();
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> service.updateSessionWithAiResult(request)).getStatusCode());
        verifyNoInteractions(sessions, planograms, stores);
    }

    @Test void unexpectedFailureDoesNotExposeInternalError() throws Exception {
        when(planograms.getPlanogramById("planogram")).thenThrow(new RuntimeException("fixture-internal-details"));
        mvc.perform(worker(COMPLETED)).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("message").value("An unexpected error occurred"))
                .andExpect(jsonPath("message").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("fixture-internal-details"))));
        verify(sessions, never()).save(any());
    }
}
