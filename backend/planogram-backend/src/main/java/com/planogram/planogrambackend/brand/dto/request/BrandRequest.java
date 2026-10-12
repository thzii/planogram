package com.planogram.planogrambackend.brand.dto.request;

import lombok.Data;

@Data
public class BrandRequest {

    private String brandName;

    private String description;

    private Boolean isActive;
}
