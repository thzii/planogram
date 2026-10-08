package com.planogram.planogrambackend.brand.dto.response;

import lombok.Data;

@Data
public class BrandResponse {

    private String brandId;

    private String brandName;

    private String description;

    private Boolean isActive;
}
