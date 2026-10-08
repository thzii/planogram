package com.planogram.planogrambackend.brand.service;

import com.planogram.planogrambackend.brand.dto.request.BrandRequest;
import com.planogram.planogrambackend.brand.dto.response.BrandResponse;
import com.planogram.planogrambackend.brand.entity.Brand;
import com.planogram.planogrambackend.brand.mapper.BrandMapper;
import com.planogram.planogrambackend.brand.repository.BrandRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BrandServiceImpl implements BrandService {

    private final BrandRepository brandRepository;
    private final BrandMapper brandMapper;

    @Override
    public BrandResponse createBrand(BrandRequest request) {

        String orgId = TenantContext.getTenantId();

        if (request.getBrandName() == null ||
                request.getBrandName().trim().isEmpty()) {

            throw new RuntimeException("Brand name is required");
        }

        String brandName = request.getBrandName().trim();

        if (brandRepository.existsByBrandNameAndOrgId(
                brandName,
                orgId
        )) {
            throw new RuntimeException(
                    "Brand already exists: " + brandName
            );
        }

        Brand brand = brandMapper.toEntity(request);

        brand.setBrandId(UUID.randomUUID().toString());
        brand.setOrgId(orgId);

        if (brand.getIsActive() == null) {
            brand.setIsActive(true);
        }

        Brand savedBrand = brandRepository.save(brand);

        return brandMapper.toResponse(savedBrand);
    }

    @Override
    public List<BrandResponse> getAllBrands() {

        String orgId = TenantContext.getTenantId();

        return brandRepository.findAllByOrgId(orgId)
                .stream()
                .map(brandMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public BrandResponse getBrandById(String id) {

        String orgId = TenantContext.getTenantId();

        Brand brand = brandRepository
                .findByBrandIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Brand not found")
                );

        return brandMapper.toResponse(brand);
    }

    @Override
    public BrandResponse updateBrand(
            String id,
            BrandRequest request
    ) {

        String orgId = TenantContext.getTenantId();

        Brand brand = brandRepository
                .findByBrandIdAndOrgId(id, orgId)
                .orElseThrow(() ->
                        new RuntimeException("Brand not found")
                );

        if (request.getBrandName() != null &&
                !request.getBrandName().trim().isEmpty()) {

            String newName = request.getBrandName().trim();

            boolean duplicate =
                    brandRepository.existsByBrandNameAndOrgId(
                            newName,
                            orgId
                    );

            if (duplicate &&
                    !newName.equalsIgnoreCase(brand.getBrandName())) {

                throw new RuntimeException(
                        "Brand already exists: " + newName
                );
            }
        }

        brandMapper.updateEntityFromRequest(
                request,
                brand
        );

        if (brand.getBrandName() != null) {
            brand.setBrandName(
                    brand.getBrandName().trim()
            );
        }

        Brand updatedBrand =
                brandRepository.save(brand);

        return brandMapper.toResponse(updatedBrand);
    }
}