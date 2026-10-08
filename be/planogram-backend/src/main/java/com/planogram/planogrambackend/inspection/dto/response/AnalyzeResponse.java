package com.planogram.planogrambackend.inspection.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyzeResponse {
    private String id;          // ID của MongoDB (nếu App cần)
    private String sessionId;   // UUID của phiên kiểm tra
    private String status;      // Trạng thái PENDING
    private String message;     // Câu thông báo cho Frontend
}