package com.planogram.planogrambackend.media.service;

import org.springframework.web.multipart.MultipartFile;
import com.planogram.planogrambackend.media.enums.MediaPurpose;

public interface MinioService {
    String uploadFile(MultipartFile file, MediaPurpose purpose) throws Exception;
    byte[] readFile(String org, String folder, String id) throws Exception;
}
