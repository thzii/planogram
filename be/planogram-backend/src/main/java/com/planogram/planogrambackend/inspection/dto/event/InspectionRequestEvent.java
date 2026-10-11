package com.planogram.planogrambackend.inspection.dto.event;

import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InspectionRequestEvent {
    private String sessionId; // Lấy ID của Mongo để Kafka dùng làm key
    private String orgId;
    private String planogramId;
    private String storeId;
    private String originalImageUrl;
    private InspectionSnapshot inspectionSnapshot;

    private Integer zoneX1;
    private Integer zoneY1;
    private Integer zoneX2;
    private Integer zoneY2;

    private Long timestamp;
}
