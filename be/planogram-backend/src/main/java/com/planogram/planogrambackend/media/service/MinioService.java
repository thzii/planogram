package com.planogram.planogrambackend.media.service;

import org.springframework.web.multipart.MultipartFile;
import com.planogram.planogrambackend.media.dto.StoredMedia;
import com.planogram.planogrambackend.media.enums.MediaPurpose;

public interface MinioService {
    StoredMedia upload(MultipartFile file, MediaPurpose purpose) throws Exception;

    default String uploadFile(MultipartFile file, MediaPurpose purpose) throws Exception {
        return upload(file, purpose).fileUrl();
    }

    void deleteFile(String objectKey) throws Exception;

    byte[] readFile(String org, String folder, String id) throws Exception;
}
