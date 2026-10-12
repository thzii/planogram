package com.planogram.planogrambackend.product.service;

import java.util.List;

public record ProductMediaCleanupEvent(String productId, List<String> objectKeys) {
    public ProductMediaCleanupEvent {
        objectKeys = objectKeys == null ? List.of() : List.copyOf(objectKeys);
    }
}
