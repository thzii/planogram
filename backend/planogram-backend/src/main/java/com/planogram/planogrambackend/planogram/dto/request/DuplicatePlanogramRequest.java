package com.planogram.planogrambackend.planogram.dto.request;

import lombok.Data;

@Data
public class DuplicatePlanogramRequest {
    private String code;
    private String name;
}
