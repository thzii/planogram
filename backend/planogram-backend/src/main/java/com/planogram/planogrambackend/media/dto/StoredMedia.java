package com.planogram.planogrambackend.media.dto;

public record StoredMedia(
        String fileUrl,
        String objectKey,
        String originalFileName,
        String mimeType,
        long fileSizeBytes
) {
}
