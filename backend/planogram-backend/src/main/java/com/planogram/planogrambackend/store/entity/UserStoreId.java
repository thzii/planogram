package com.planogram.planogrambackend.store.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class UserStoreId implements Serializable {

    @Column(name = "UserID", nullable = false, length = 64)
    private String userId;

    @Column(name = "StoreID", nullable = false, length = 64)
    private String storeId;
}
