package com.planogram.planogrambackend.inspection.dto.request;

import lombok.Data;

@Data
public class AnalyzeRequest {
    private String planogramId;
    private String storeId;
    private String originalImageUrl;
    private Boolean fullShelfConfirmed;
    private Boolean emptyShelfConfirmed;
    private com.planogram.planogrambackend.inspection.document.embedded.ShelfGeometry shelfGeometry;

    // Tọa độ vùng kệ
    private Integer zoneX1;
    private Integer zoneY1;
    private Integer zoneX2;
    private Integer zoneY2;
}
