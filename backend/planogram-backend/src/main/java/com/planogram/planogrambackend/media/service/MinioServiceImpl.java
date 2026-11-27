package com.planogram.planogrambackend.media.service;

import com.planogram.planogrambackend.media.enums.MediaPurpose;
import com.planogram.planogrambackend.media.dto.StoredMedia;
import io.minio.*;
import io.minio.errors.ErrorResponseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.UUID;

@Service
public class MinioServiceImpl implements MinioService {
    public static final long MAX_BYTES = 20 * 1024 * 1024; // Keep aligned with Spring multipart and browser limits.
    private final MinioClient minioClient;
    private final String bucketName;

    public MinioServiceImpl(MinioClient minioClient, @Value("${minio.bucket-name}") String legacyBucket,
                            @Value("${MINIO_PRIVATE_BUCKET:}") String privateBucket) {
        this.minioClient = minioClient;
        this.bucketName = privateBucket.isBlank() ? legacyBucket + "-private" : privateBucket;
        if (bucketName.equals(legacyBucket)) throw new IllegalArgumentException("Private media bucket must differ from legacy bucket");
    }

    private void requirePrivateBucket(boolean create) throws Exception {
        if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build())) {
            if (!create) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media not found");
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
        }
        // Never alter an existing policy. Refuse any policy rather than assume it is private.
        try {
            String policy = minioClient.getBucketPolicy(GetBucketPolicyArgs.builder().bucket(bucketName).build());
            if (policy != null && !policy.isBlank()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Private media bucket requires owner review");
            }
        } catch (ErrorResponseException e) {
            if (!"NoSuchBucketPolicy".equals(e.errorResponse().code())) throw e;
        }
    }

    @Override public StoredMedia upload(MultipartFile file, MediaPurpose purpose) throws Exception {
        String org = MediaAccess.organization();
        var auth = SecurityContextHolder.getContext().getAuthentication();
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean inspector = auth.getAuthorities().stream().anyMatch(a -> "ROLE_FIELD_AGENT".equals(a.getAuthority())
                || "ROLE_SALES_MANAGER".equals(a.getAuthority()));
        if (!admin && (purpose == MediaPurpose.PRODUCT_REFERENCE || !inspector)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Media upload is not authorized");
        }
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image is required");
        try {
            var type = MediaType.parseMediaType(file.getContentType());
            if (!"image".equalsIgnoreCase(type.getType()) || type.isWildcardSubtype()) {
                throw new IllegalArgumentException();
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "A concrete image content type is required");
        }
        if (file.getSize() > MAX_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image exceeds upload limit");
        byte[] bytes = file.getBytes();
        if (bytes.length > MAX_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image exceeds upload limit");
        String format;
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported or malformed image");
            var reader = readers.next();
            try {
                reader.setInput(input);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > 20_000_000) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image dimensions exceed limit");
                reader.read(0); // Verify actual decodability, not merely a claimed MIME header.
                format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
            } finally { reader.dispose(); }
        } catch (ResponseStatusException e) { throw e;
        } catch (Exception e) { throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Malformed image"); }
        Map<String, String> mimeTypes = Map.of("png", "image/png", "jpeg", "image/jpeg", "gif", "image/gif",
                "bmp", "image/bmp", "wbmp", "image/vnd.wap.wbmp");
        String mime = mimeTypes.get(format);
        if (mime == null) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported image format");
        String id = UUID.randomUUID() + "." + ("jpeg".equals(format) ? "jpg" : format);
        String key = MediaAccess.objectKey(org, purpose.getFolder(), id);
        requirePrivateBucket(true);
        try (var input = new ByteArrayInputStream(bytes)) {
            minioClient.putObject(PutObjectArgs.builder().bucket(bucketName).object(key)
                    .stream(input, bytes.length, -1).contentType(mime).build());
        }
        return new StoredMedia(
                MediaAccess.PREFIX + org + "/" + purpose.getFolder() + "/" + id,
                key,
                file.getOriginalFilename(),
                mime,
                (long) bytes.length);
    }

    @Override public void deleteFile(String objectKey) throws Exception {
        MediaAccess.requireOwnedObjectKey(objectKey);
        requirePrivateBucket(false);
        minioClient.removeObject(RemoveObjectArgs.builder().bucket(bucketName).object(objectKey).build());
    }

    @Override public byte[] readFile(String org, String folder, String id) throws Exception {
        String key = MediaAccess.objectKey(org, folder, id); // Authorization before storage access.
        requirePrivateBucket(false);
        try (var input = minioClient.getObject(GetObjectArgs.builder().bucket(bucketName).object(key).build())) {
            byte[] bytes = input.readNBytes((int) MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Media exceeds limit");
            return bytes;
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code()) || "NoSuchObject".equals(e.errorResponse().code())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media not found");
            }
            throw e;
        }
    }
}
