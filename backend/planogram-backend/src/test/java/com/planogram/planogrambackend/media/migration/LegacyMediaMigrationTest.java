package com.planogram.planogrambackend.media.migration;

import io.minio.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Pure migration/storage fixtures. Never connects to infrastructure or boots Spring. */
class LegacyMediaMigrationTest {
    private LegacyMediaMigration.Storage storage;
    private LegacyMediaMigration.Records records;
    private LegacyMediaMigration engine;
    private byte[] png;
    private LegacyMediaMigration.Reference reference(String kind, String org, String folder, String url, String issue) {
        return new LegacyMediaMigration.Reference(kind, kind + "-id", org, folder, url, issue);
    }
    private LegacyMediaMigration.Entry entry() {
        return engine.inventory(List.of(reference("PRODUCT", "org-a", "products", "http://localhost:9000/legacy/old.png", null))).getFirst();
    }
    @BeforeEach void setup() throws Exception {
        storage = mock(LegacyMediaMigration.Storage.class);records = mock(LegacyMediaMigration.Records.class);
        engine = new LegacyMediaMigration("http://localhost:9000", "legacy", storage, records);
        var output = new ByteArrayOutputStream();ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);png = output.toByteArray();
        when(storage.readLegacy("old.png")).thenReturn(png);
        when(storage.createTargetOnly(anyString(), any(), anyString())).thenReturn(true);
        when(records.replaceIfUnchanged(any(), anyString())).thenReturn(true);
    }
    @ParameterizedTest @ValueSource(strings = {"PRODUCT", "REFERENCE", "OriginalImageUrl", "ResultImageUrl"})
    void authoritativeProductAndSessionOwnershipDeterminesNamespace(String kind) throws Exception {
        String folder = kind.endsWith("ImageUrl") ? "inspections" : "products";
        var entry = engine.inventory(List.of(reference(kind, "org-a", folder, "http://localhost:9000/legacy/old.png", null))).getFirst();
        when(storage.readTargetIfPresent(anyString())).thenReturn(null, png);
        assertTrue(engine.process(entry, true).updated());
        var key = ArgumentCaptor.forClass(String.class);verify(storage).createTargetOnly(key.capture(), eq(png), eq("image/png"));
        assertTrue(key.getValue().startsWith("organizations/org-a/" + folder + "/"));
        verify(records).replaceIfUnchanged(eq(entry.reference()), eq(key.getValue().replace("organizations/", "/api/media/files/")));
    }
    @Test void dryRunReadsAndValidatesButPerformsNoWrites() throws Exception {
        assertEquals("DRY_RUN", engine.process(entry(), false).outcome());
        verify(storage).readLegacy("old.png");verify(storage, never()).createTargetOnly(any(), any(), any());
        verify(storage, never()).requirePrivate();verifyNoInteractions(records);
    }
    @Test void unknownOwnerAndInconsistentProductReferenceAreSkipped() {
        for (var reference : List.of(reference("COMPETITOR", null, "products", "http://localhost:9000/legacy/shared.png", "Global resource"),
                reference("REFERENCE", "org-a", "products", "http://localhost:9000/legacy/old.png", "Parent mismatch"))) {
            assertEquals("AMBIGUOUS", engine.process(engine.inventory(List.of(reference)).getFirst(), true).outcome());
        }
        verifyNoInteractions(storage, records);
    }
    @Test void sourceSharedAcrossOrganizationsOrUnresolvedReferenceIsAmbiguous() {
        var a = reference("PRODUCT", "org-a", "products", "http://localhost:9000/legacy/old.png", null);
        var b = reference("PRODUCT", "org-b", "products", a.url(), null);
        assertTrue(engine.inventory(List.of(a, b)).stream().allMatch(e -> e.classification().equals("AMBIGUOUS")));
        var unknown = reference("COMPETITOR", null, "products", a.url(), "Global");
        assertTrue(engine.inventory(List.of(a, unknown)).stream().allMatch(e -> e.classification().equals("AMBIGUOUS")));
    }
    @Test void validAlreadyPrivateReferenceIsNeverRewritten() {
        String url = "/api/media/files/org-a/products/11111111-1111-4111-8111-111111111111.png";
        assertEquals("ALREADY_PRIVATE", engine.process(engine.inventory(List.of(reference("PRODUCT", "org-a", "products", url, null))).getFirst(), true).outcome());
        assertEquals("AMBIGUOUS", engine.inventory(List.of(reference("PRODUCT", "org-b", "products", url, null))).getFirst().classification());
        verifyNoInteractions(storage, records);
    }
    @Test void externalSignedCredentialAndTraversalUrlsAreSkippedWithoutHttpFetch() {
        for (String url : List.of("https://external.example/legacy/image.png", "http://localhost:9000/legacy/a.png?token=secret",
                "http://user:secret@localhost:9000/legacy/a.png", "http://localhost:9000/other/a.png",
                "http://localhost:9000/legacy/../a.png", "http://localhost:9000/legacy/%2e%2e/a.png")) {
            assertEquals("SKIPPED", engine.inventory(List.of(reference("PRODUCT", "org-a", "products", url, null))).getFirst().classification());
        }
        verifyNoInteractions(storage, records);
    }
    @Test void verifiedCopyPrecedesDatabaseUpdate() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(null, png);
        var result = engine.process(entry(), true);assertTrue(result.copied());assertTrue(result.verified());assertTrue(result.updated());
        var order = inOrder(storage, records);
        order.verify(storage).readLegacy("old.png");order.verify(storage).requirePrivate();
        order.verify(storage).readTargetIfPresent(anyString());order.verify(storage).createTargetOnly(anyString(), eq(png), eq("image/png"));
        order.verify(storage).readTargetIfPresent(anyString());order.verify(storage).readLegacy("old.png");
        order.verify(storage).requirePrivate();order.verify(records).replaceIfUnchanged(any(), anyString());
    }
    @Test void existingIdenticalTargetIsReusedOnRerunWithoutDuplicateObjects() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(png);
        assertTrue(engine.process(entry(), true).updated());assertTrue(engine.process(entry(), true).updated());
        verify(storage, never()).createTargetOnly(any(), any(), any());
        var urls = ArgumentCaptor.forClass(String.class);verify(records, times(2)).replaceIfUnchanged(any(), urls.capture());
        assertEquals(urls.getAllValues().get(0), urls.getAllValues().get(1));
    }
    @Test void existingDifferentTargetIsNeverOverwrittenOrLinked() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(new byte[]{1});
        assertEquals("FAILED", engine.process(entry(), true).outcome());
        verify(storage, never()).createTargetOnly(any(), any(), any());verifyNoInteractions(records);
    }
    @Test void concurrentTargetCreationIsVerifiedAndNotCountedAsOwnCopy() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(null, png);
        when(storage.createTargetOnly(anyString(), any(), anyString())).thenReturn(false);
        var result = engine.process(entry(), true);
        assertFalse(result.copied());assertTrue(result.verified());assertTrue(result.updated());
    }
    @Test void failedCopyOrReadDoesNotUpdateDatabase() throws Exception {
        doThrow(new IllegalStateException("sensitive SDK detail")).when(storage).createTargetOnly(any(), any(), any());
        var result = engine.process(entry(), true);assertEquals("FAILED", result.outcome());
        assertFalse(result.reason().contains("sensitive"));verifyNoInteractions(records);
        when(storage.readLegacy(any())).thenThrow(new IllegalStateException("offline"));
        assertEquals("FAILED", engine.process(entry(), true).outcome());verifyNoInteractions(records);
    }
    @Test void failedVerificationOrChangedLegacyBytesDoesNotUpdateDatabase() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(null, new byte[]{1});
        assertFalse(engine.process(entry(), true).updated());verifyNoInteractions(records);
        when(storage.readTargetIfPresent(anyString())).thenReturn(png);
        when(storage.readLegacy(anyString())).thenReturn(png, new byte[]{1});
        assertFalse(engine.process(entry(), true).updated());verifyNoInteractions(records);
    }
    @Test void invalidOversizedOrUnsupportedImageIsNotCopied() throws Exception {
        for (byte[] bytes : List.of(new byte[]{1, 2}, new byte[(int) com.planogram.planogrambackend.media.service.MinioServiceImpl.MAX_BYTES + 1], "<svg/>".getBytes())) {
            when(storage.readLegacy(any())).thenReturn(bytes);assertEquals("FAILED", engine.process(entry(), true).outcome());
        }
        verify(storage, never()).createTargetOnly(any(), any(), any());verifyNoInteractions(records);
    }
    @Test void publicTargetPolicyPreventsCopyAndDatabaseUpdate() throws Exception {
        doThrow(new IllegalStateException("public")).when(storage).requirePrivate();
        assertEquals("FAILED", engine.process(entry(), true).outcome());
        verify(storage, never()).createTargetOnly(any(), any(), any());verifyNoInteractions(records);
    }
    @Test void changedDatabaseReferenceReportsConflictAndLeavesVerifiedCopyRecoverable() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(png);
        when(records.replaceIfUnchanged(any(), anyString())).thenReturn(false);
        var result = engine.process(entry(), true);assertEquals("CONFLICT", result.outcome());assertTrue(result.verified());assertFalse(result.updated());
    }
    @Test void adapterUsesConditionalCreateAndNeverChangesPolicy() throws Exception {
        var minio = mock(MinioClient.class);when(minio.bucketExists(any())).thenReturn(true);
        var adapter = new LegacyMediaStorage(minio, "legacy", "private");adapter.createTargetOnly("organizations/org-a/products/id.png", png, "image/png");
        var args = ArgumentCaptor.forClass(PutObjectArgs.class);verify(minio).putObject(args.capture());
        assertEquals("private", args.getValue().bucket());assertEquals("*", args.getValue().extraHeaders().get("If-None-Match").iterator().next());
        verify(minio, never()).setBucketPolicy(any());verify(minio, never()).removeObject(any());verify(minio, never()).makeBucket(any());
    }
    @Test void adapterRefusesSameBucketMissingBucketAndExistingPolicy() throws Exception {
        var minio = mock(MinioClient.class);assertThrows(IllegalArgumentException.class, () -> new LegacyMediaStorage(minio, "same", "same"));
        var adapter = new LegacyMediaStorage(minio, "legacy", "private");assertThrows(IllegalStateException.class, adapter::requirePrivate);
        when(minio.bucketExists(any())).thenReturn(true);when(minio.getBucketPolicy(any())).thenReturn("{policy}");
        assertThrows(IllegalStateException.class, adapter::requirePrivate);verify(minio, never()).putObject(any());
    }
    @Test void helpDoesNotInitializeApplicationOrReadConfiguration() { LegacyMediaMigrationTool.main(new String[]{"--help"}); }

    @Test void migratedUrlUsesUnchangedF06SameOrgCrossOrgAndAnonymousReadRules() throws Exception {
        when(storage.readTargetIfPresent(anyString())).thenReturn(png);
        assertTrue(engine.process(entry(), true).updated());
        var urls = ArgumentCaptor.forClass(String.class);verify(records).replaceIfUnchanged(any(), urls.capture());
        String id = urls.getValue().substring(urls.getValue().lastIndexOf('/') + 1);
        var minio = mock(MinioClient.class);when(minio.bucketExists(any())).thenReturn(true);
        var input = mock(GetObjectResponse.class);when(input.readNBytes(anyInt())).thenReturn(png);when(minio.getObject(any())).thenReturn(input);
        var service = new com.planogram.planogrambackend.media.service.MinioServiceImpl(minio, "legacy", "private");
        var context = org.springframework.security.core.context.SecurityContextHolder.getContext();
        context.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("fixture", null, List.of()));
        try {
            com.planogram.planogrambackend.common.multitenancy.TenantContext.setTenantId("org-a");
            assertArrayEquals(png, service.readFile("org-a", "products", id));
            com.planogram.planogrambackend.common.multitenancy.TenantContext.setTenantId("org-b");
            assertEquals(403, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                    () -> service.readFile("org-a", "products", id)).getStatusCode().value());
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
            assertEquals(401, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                    () -> service.readFile("org-a", "products", id)).getStatusCode().value());
            var read = ArgumentCaptor.forClass(GetObjectArgs.class);verify(minio).getObject(read.capture());
            assertEquals("organizations/org-a/products/" + id, read.getValue().object());assertEquals("private", read.getValue().bucket());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
            com.planogram.planogrambackend.common.multitenancy.TenantContext.clear();
        }
    }
}
