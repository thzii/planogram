package com.planogram.planogrambackend.media.controller;

import com.planogram.planogrambackend.media.dto.response.UploadResponse;
import com.planogram.planogrambackend.media.enums.MediaPurpose;
import com.planogram.planogrambackend.media.mapper.MediaMapper;
import com.planogram.planogrambackend.media.service.MinioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;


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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is empty");
        }

        String contentType = file.getContentType();
        if (contentType == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Image content type is required");
        }
        final MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(contentType);
        } catch (InvalidMediaTypeException exception) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Invalid image content type");
        }
        if (!"image".equalsIgnoreCase(mediaType.getType()) || mediaType.isWildcardSubtype()) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "File must have a concrete image content type");
        }

        String fileUrl = minioService.uploadFile(
                file,
                purpose
        );

        UploadResponse response =
                mediaMapper.toUploadResponse(fileUrl);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/files/{org}/{folder}/{id}")
    public ResponseEntity<byte[]> readFile(@PathVariable String org, @PathVariable String folder,
                                           @PathVariable String id) throws Exception {
        byte[] bytes = minioService.readFile(org, folder, id);
        String extension = id.substring(id.lastIndexOf('.') + 1);
        String mime = switch (extension) {
            case "jpg" -> "image/jpeg";
            case "wbmp" -> "image/vnd.wap.wbmp";
            default -> "image/" + extension;
        };
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(mime))
                .header("Cache-Control", "no-store")
                .header("X-Content-Type-Options", "nosniff").body(bytes);
    }
}
