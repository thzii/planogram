package com.planogram.planogrambackend.product.controller;

import com.planogram.planogrambackend.product.dto.request.EmbeddingResultRequest;
import com.planogram.planogrambackend.product.dto.response.ProductImageEmbeddingResponse;
import com.planogram.planogrambackend.product.dto.response.RecognitionCandidateResponse;
import com.planogram.planogrambackend.product.service.ProductEmbeddingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class ProductEmbeddingWorkerController {

    private final ProductEmbeddingService embeddingService;

    @PostMapping("/product-image-embeddings/{embeddingId}/result")
    public ResponseEntity<ProductImageEmbeddingResponse> applyResult(
            @PathVariable String embeddingId,
            @RequestBody EmbeddingResultRequest request) {
        return ResponseEntity.ok(embeddingService.applyResult(embeddingId, request));
    }

    @GetMapping("/recognition/candidates")
    public ResponseEntity<List<RecognitionCandidateResponse>> getCandidates(
            @RequestParam String modelName,
            @RequestParam String modelVersion,
            @RequestParam String embeddingType,
            @RequestParam String preprocessingVersion,
            @RequestParam Integer vectorDimension) {
        return ResponseEntity.ok(embeddingService.getRecognitionCandidates(
                modelName, modelVersion, embeddingType, preprocessingVersion, vectorDimension));
    }
}
