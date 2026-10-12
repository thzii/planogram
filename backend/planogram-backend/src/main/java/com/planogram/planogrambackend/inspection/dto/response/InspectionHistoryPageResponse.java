package com.planogram.planogrambackend.inspection.dto.response;

import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class InspectionHistoryPageResponse {
    List<InspectionHistoryItemResponse> content;
    int page;
    int size;
    long totalElements;
    int totalPages;
    boolean first;
    boolean last;
}
