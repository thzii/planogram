package com.planogram.planogrambackend.product.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductReferenceImageResponse {

    private String referenceImageId;

    private String imageUrl;
}
