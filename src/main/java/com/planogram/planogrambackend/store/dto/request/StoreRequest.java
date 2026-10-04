package com.planogram.planogrambackend.store.dto.request;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StoreRequest {

    private String storeCode;

    private String storeName;

    private String storeType;

    private String address;

    private String region;

    private BigDecimal gpsLat;

    private BigDecimal gpsLong;

    private String ownerName;

    private String ownerPhone;

    private Boolean isActive;
}