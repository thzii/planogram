package com.planogram.planogrambackend.media.controller;

import com.planogram.planogrambackend.media.dto.response.UploadResponse;
import com.planogram.planogrambackend.media.enums.MediaPurpose;
import com.planogram.planogrambackend.media.mapper.MediaMapper;
import com.planogram.planogrambackend.media.service.MinioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
public class MinioController {

    private final MinioService minioService;
    private final MediaMapper mediaMapper;

    @PostMapping("/upload")
    public ResponseEntity<UploadResponse> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("purpose") MediaPurpose purpose
    ) throws Exception {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        if (file.getContentType() == null ||
                !file.getContentType().startsWith("image/")) {
            throw new IllegalArgumentException("File must be an image");
        }

        String originalFilename = file.getOriginalFilename();

        String extension = "";

        if (originalFilename != null) {
            int lastDotIndex = originalFilename.lastIndexOf('.');

            if (lastDotIndex >= 0) {
                extension = originalFilename.substring(lastDotIndex);
            }
        }

        String objectName =
                purpose.getFolder()
                        + "/"
                        + UUID.randomUUID()
                        + extension;

        String fileUrl = minioService.uploadFile(
                file,
                objectName
        );

        UploadResponse response =
                mediaMapper.toUploadResponse(fileUrl);

        return ResponseEntity.ok(response);
    }
}
