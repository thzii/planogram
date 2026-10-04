package com.planogram.planogrambackend.store.dto.response;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StoreResponse {

    private String storeId;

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