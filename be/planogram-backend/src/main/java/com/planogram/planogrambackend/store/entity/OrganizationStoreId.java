package com.planogram.planogrambackend.store.entity;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class OrganizationStoreId implements Serializable {

    private String orgId;
    private String storeId;
}