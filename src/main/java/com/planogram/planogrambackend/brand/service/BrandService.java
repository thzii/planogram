package com.planogram.planogrambackend.brand.service;

import com.planogram.planogrambackend.brand.dto.request.BrandRequest;
import com.planogram.planogrambackend.brand.dto.response.BrandResponse;

import java.util.List;

public interface BrandService {

    BrandResponse createBrand(BrandRequest request);

    List<BrandResponse> getAllBrands();

    BrandResponse getBrandById(String id);

    BrandResponse updateBrand(
            String id,
            BrandRequest request
    );
}