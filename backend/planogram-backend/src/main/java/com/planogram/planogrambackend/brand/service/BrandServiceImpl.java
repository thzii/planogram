package com.planogram.planogrambackend.brand.service;

import com.planogram.planogrambackend.brand.dto.request.BrandRequest;
import com.planogram.planogrambackend.brand.dto.response.BrandResponse;
import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.mapper.BrandMapper;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BrandServiceImpl implements BrandService {

    private final BrandRepository brandRepository;
    private final BrandMapper brandMapper;

    @Override
    @Transactional
    public BrandResponse createBrand(BrandRequest request) {
        String brandName = requireName(request == null ? null : request.getBrandName());
        if (brandRepository.existsByBrandName(brandName)) {
            throw new RuntimeException("Brand already exists: " + brandName);
        }

        Brand brand = brandMapper.toEntity(request);
        brand.setBrandId(UUID.randomUUID().toString());
        brand.setBrandName(brandName);
        brand.setDescription(trimToNull(brand.getDescription()));
        if (brand.getIsActive() == null) {
            brand.setIsActive(true);
        }
        return brandMapper.toResponse(brandRepository.save(brand));
    }

    @Override
    public List<BrandResponse> getAllBrands() {
        return brandRepository.findAll().stream().map(brandMapper::toResponse).toList();
    }

    @Override
    public BrandResponse getBrandById(String id) {
        return brandMapper.toResponse(brandRepository.findByBrandId(id)
                .orElseThrow(() -> new RuntimeException("Brand not found")));
    }

    @Override
    @Transactional
    public BrandResponse updateBrand(String id, BrandRequest request) {
        Brand brand = brandRepository.findByBrandId(id)
                .orElseThrow(() -> new RuntimeException("Brand not found"));
        String brandName = requireName(request == null ? null : request.getBrandName());
        if (brandRepository.existsByBrandNameAndBrandIdNot(brandName, id)) {
            throw new RuntimeException("Brand already exists: " + brandName);
        }

        brandMapper.updateEntityFromRequest(request, brand);
        brand.setBrandName(brandName);
        brand.setDescription(trimToNull(brand.getDescription()));
        return brandMapper.toResponse(brandRepository.save(brand));
    }

    private String requireName(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw new RuntimeException("Brand name is required");
        }
        return normalized;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
