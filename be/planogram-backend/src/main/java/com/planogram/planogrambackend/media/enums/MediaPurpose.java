package com.planogram.planogrambackend.media.enums;

public enum MediaPurpose {

    PRODUCT_REFERENCE("products"),

    INSPECTION_IMAGE("inspections");

    private final String folder;

    MediaPurpose(String folder) {
        this.folder = folder;
    }

    public String getFolder() {
        return folder;
    }
}