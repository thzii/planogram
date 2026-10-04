package com.planogram.planogrambackend.media.service;

import org.springframework.web.multipart.MultipartFile;

public interface MinioService {
    String uploadFile(MultipartFile file, String objectName) throws Exception;
}