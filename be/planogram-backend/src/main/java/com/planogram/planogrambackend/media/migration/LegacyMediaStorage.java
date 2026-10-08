package com.planogram.planogrambackend.media.migration;

import com.planogram.planogrambackend.media.service.MinioServiceImpl;
import io.minio.*;
import io.minio.errors.ErrorResponseException;
import java.io.ByteArrayInputStream;
import java.util.*;

/** Uses existing MinIO SDK. Does not create buckets or change any policy. */
final class LegacyMediaStorage implements LegacyMediaMigration.Storage {
    private final MinioClient client;
    private final String legacy, target;
    LegacyMediaStorage(MinioClient client, String legacy, String target) {
        if (legacy.equals(target)) throw new IllegalArgumentException("Private bucket must differ");
        this.client = client;this.legacy = legacy;this.target = target;
    }
    Set<String> legacyObjects() throws Exception {
        Set<String> keys = new HashSet<>();
        for (var result : client.listObjects(ListObjectsArgs.builder().bucket(legacy).recursive(true).build()))
            keys.add(result.get().objectName());
        return keys;
    }
    public void requirePrivate() throws Exception {
        if (!client.bucketExists(BucketExistsArgs.builder().bucket(target).build())) throw new IllegalStateException("Private bucket missing");
        try {
            String policy = client.getBucketPolicy(GetBucketPolicyArgs.builder().bucket(target).build());
            if (policy != null && !policy.isBlank()) throw new IllegalStateException("Private bucket policy requires review");
        } catch (ErrorResponseException e) {
            if (!"NoSuchBucketPolicy".equals(e.errorResponse().code())) throw e;
        }
    }
    public byte[] readLegacy(String key) throws Exception { return read(legacy, key); }
    private byte[] read(String bucket, String key) throws Exception {
        try (var input = client.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            byte[] bytes = input.readNBytes((int) MinioServiceImpl.MAX_BYTES + 1);
            if (bytes.length > MinioServiceImpl.MAX_BYTES) throw new IllegalArgumentException("Media exceeds existing read limit");
            return bytes;
        }
    }
    public byte[] readTargetIfPresent(String key) throws Exception {
        requirePrivate();
        try { return read(target, key); }
        catch (ErrorResponseException e) {
            if (Set.of("NoSuchKey", "NoSuchObject").contains(e.errorResponse().code())) return null;
            throw e;
        }
    }
    public boolean createTargetOnly(String key, byte[] bytes, String mime) throws Exception {
        requirePrivate();
        try (var input = new ByteArrayInputStream(bytes)) {
            client.putObject(PutObjectArgs.builder().bucket(target).object(key)
                    .extraHeaders(Map.of("If-None-Match", "*"))
                    .stream(input, bytes.length, -1).contentType(mime).build());
            return true;
        } catch (ErrorResponseException e) {
            // Concurrently created targets are subsequently read and verified, never overwritten.
            if (!Set.of("PreconditionFailed", "ConditionalRequestConflict").contains(e.errorResponse().code())) throw e;
            return false;
        }
    }
}
