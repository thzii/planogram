package com.planogram.planogrambackend.store.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StoreRequest {

    @Size(max = 100)
    private String storeCode;

    @NotBlank
    @Size(max = 255)
    private String storeName;

    @Size(max = 500)
    private String address;

    @Size(max = 150)
    private String region;

    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    @Digits(integer = 3, fraction = 7)
    private BigDecimal gpsLat;

    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    @Digits(integer = 3, fraction = 7)
    private BigDecimal gpsLong;

    @Size(max = 150)
    private String ownerName;

    @Size(max = 30)
    private String ownerPhone;

    private Boolean isActive;
}
