package com.planogram.planogrambackend.product.controller;

import com.planogram.planogrambackend.product.dto.response.ProductImageEmbeddingResponse;
import com.planogram.planogrambackend.product.dto.response.ProductImageResponse;
import com.planogram.planogrambackend.product.service.ProductImageService;
import com.planogram.planogrambackend.product.service.ProductEmbeddingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/products/{productId}/images")
@RequiredArgsConstructor
public class ProductImageController {

    private final ProductImageService productImageService;
    private final ProductEmbeddingService productEmbeddingService;

    @PostMapping
    public ResponseEntity<List<ProductImageResponse>> uploadImages(
            @PathVariable String productId,
            @RequestParam("files") List<MultipartFile> files) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productImageService.uploadImages(productId, files));
    }

    @GetMapping
    public ResponseEntity<List<ProductImageResponse>> getImages(@PathVariable String productId) {
        return ResponseEntity.ok(productImageService.getImages(productId));
    }

    @GetMapping("/{imageId}")
    public ResponseEntity<ProductImageResponse> getImage(
            @PathVariable String productId, @PathVariable String imageId) {
        return ResponseEntity.ok(productImageService.getImage(productId, imageId));
    }

    @DeleteMapping("/{imageId}")
    public ResponseEntity<ProductImageResponse> disableImage(
            @PathVariable String productId, @PathVariable String imageId) {
        return ResponseEntity.ok(productImageService.disableImage(productId, imageId));
    }

    @PutMapping("/{imageId}/thumbnail")
    public ResponseEntity<ProductImageResponse> setThumbnail(
            @PathVariable String productId, @PathVariable String imageId) {
        return ResponseEntity.ok(productImageService.setThumbnail(productId, imageId));
    }

    @GetMapping("/{imageId}/embeddings")
    public ResponseEntity<List<ProductImageEmbeddingResponse>> getEmbeddings(
            @PathVariable String productId, @PathVariable String imageId) {
        return ResponseEntity.ok(productImageService.getEmbeddings(productId, imageId));
    }

    @PostMapping("/{imageId}/embeddings")
    public ResponseEntity<ProductImageEmbeddingResponse> prepareEmbedding(
            @PathVariable String productId, @PathVariable String imageId) {
        return ResponseEntity.accepted()
                .body(productEmbeddingService.prepareConfiguredEmbedding(productId, imageId));
    }

    @PostMapping("/{imageId}/embeddings/{embeddingId}/retry")
    public ResponseEntity<ProductImageEmbeddingResponse> retryEmbedding(
            @PathVariable String productId,
            @PathVariable String imageId,
            @PathVariable String embeddingId) {
        return ResponseEntity.accepted()
                .body(productEmbeddingService.retry(productId, imageId, embeddingId));
    }
}
