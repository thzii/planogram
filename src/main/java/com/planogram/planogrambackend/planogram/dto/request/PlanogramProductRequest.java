package com.planogram.planogrambackend.planogram.dto.request;

import lombok.Data;

@Data
public class PlanogramProductRequest {

    private String productId;

    private Integer expectedQuantity;

    private Integer expectedRow;

    private Integer expectedOrder;

    private String expectedPosition;
}