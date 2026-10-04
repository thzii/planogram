package com.planogram.planogrambackend.brand.controller;

import com.planogram.planogrambackend.brand.dto.request.BrandRequest;
import com.planogram.planogrambackend.brand.dto.response.BrandResponse;
import com.planogram.planogrambackend.brand.service.BrandService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/brands")
@RequiredArgsConstructor
public class BrandController {

    private final BrandService brandService;

    @PostMapping
    public ResponseEntity<BrandResponse> createBrand(
            @RequestBody BrandRequest request
    ) {
        return ResponseEntity.ok(
                brandService.createBrand(request)
        );
    }

    @GetMapping
    public ResponseEntity<List<BrandResponse>> getAllBrands() {
        return ResponseEntity.ok(
                brandService.getAllBrands()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<BrandResponse> getBrandById(
            @PathVariable String id
    ) {
        return ResponseEntity.ok(
                brandService.getBrandById(id)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<BrandResponse> updateBrand(
            @PathVariable String id,
            @RequestBody BrandRequest request
    ) {
        return ResponseEntity.ok(
                brandService.updateBrand(id, request)
        );
    }
}