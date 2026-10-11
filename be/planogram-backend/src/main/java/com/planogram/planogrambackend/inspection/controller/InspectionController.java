package com.planogram.planogrambackend.inspection.controller;

import com.planogram.planogrambackend.inspection.document.AnalysisSession;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.inspection.dto.request.AnalyzeRequest;
import com.planogram.planogrambackend.inspection.dto.response.AnalyzeResponse;
import com.planogram.planogrambackend.inspection.dto.response.SessionResultResponse;
import com.planogram.planogrambackend.inspection.dto.response.InspectionHistoryPageResponse;
import com.planogram.planogrambackend.inspection.mapper.InspectionMapper;
import com.planogram.planogrambackend.inspection.service.InspectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;

@RestController
@RequestMapping("/api/inspections")
@RequiredArgsConstructor
public class InspectionController {

    private final InspectionService inspectionService;
    private final InspectionMapper inspectionMapper;

    @GetMapping
    public ResponseEntity<InspectionHistoryPageResponse> getHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String storeId,
            @RequestParam(required = false) String planogramId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdTo) {
        return ResponseEntity.ok(inspectionService.getHistory(
                page, size, storeId, planogramId, status, createdFrom, createdTo));
    }

    @PostMapping("/analyze")
    public ResponseEntity<AnalyzeResponse> createAnalysisSession(@RequestBody AnalyzeRequest request) {

        AnalysisSession session = inspectionService.createAnalysisSession(request);

        AnalyzeResponse response = inspectionMapper.toAnalyzeResponse(session);
        response.setMessage("Yêu cầu đã được đưa vào hàng đợi AI xử lý");

        return ResponseEntity.accepted().body(response);
    }
    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionResultResponse> getSessionStatus(@PathVariable String sessionId) {

        AnalysisSession session = inspectionService.getSessionById(sessionId);
        SessionResultResponse response = inspectionMapper.toSessionResultResponse(session);

        return ResponseEntity.ok(response);
    }
    @PostMapping("/ai-callback")
    public ResponseEntity<?> receiveAiResult(@RequestBody AiResultRequest request) {
        try {
            inspectionService.updateSessionWithAiResult(request);
            return ResponseEntity.ok(Map.of("message", "Cập nhật kết quả AI thành công cho session: " + request.getSessionId()));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getReason() != null
                    ? e.getReason() : "AI callback rejected"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "AI callback could not be applied"));
        }
    }
}
