package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot;
import com.planogram.planogrambackend.inspection.dto.request.AiResultRequest;
import com.planogram.planogrambackend.planogram.document.CompliancePolicy;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Reject inconsistent audit callbacks before persisting the authoritative result. */
final class AuditSnapshotValidator {
    private AuditSnapshotValidator() {}
    // BSON dates persist milliseconds; queued JSON can retain nanoseconds.
    static boolean sameCaptureEvidence(InspectionSnapshot.CaptureEvidence frozen,
                                       InspectionSnapshot.CaptureEvidence returned) {
        if (frozen == null || returned == null) return frozen == returned;
        return Objects.equals(frozen.getFullShelfConfirmed(), returned.getFullShelfConfirmed())
                && Objects.equals(frozen.getEmptyShelfConfirmed(), returned.getEmptyShelfConfirmed())
                && Objects.equals(frozen.getSource(), returned.getSource())
                && Objects.equals(frozen.getConfirmedBy(), returned.getConfirmedBy())
                && Objects.equals(frozen.getConfirmedAt() == null ? null : frozen.getConfirmedAt().truncatedTo(ChronoUnit.MILLIS),
                                  returned.getConfirmedAt() == null ? null : returned.getConfirmedAt().truncatedTo(ChronoUnit.MILLIS));
    }

    static void validate(AiResultRequest request, InspectionSnapshot snapshot) {
        var result = request.getComplianceResult();
        if (snapshot == null || result.getRuleResults() == null || result.getRuleResults().isEmpty()
                || result.getMetricResults() == null || result.getCompliancePolicy() == null
                || !Objects.equals(CompliancePolicy.copyOf(snapshot.getCompliancePolicy()), result.getCompliancePolicy())
                || !sameCaptureEvidence(snapshot.getCaptureEvidence(), result.getCaptureEvidence())
                || !"FACING_PLACEMENT".equals(result.getScoreScope())) throw invalid();
        int passed = 0, failed = 0, unknown = 0;
        Set<String> ids = new HashSet<>();
        Set<String> types = Set.of("CONFIGURATION", "CAPTURE_SCOPE", "SKU_PRESENCE", "BLOCK_PLACEMENT",
                "FACING_COUNT", "UNAUTHORIZED_PRODUCTS", "EXTRA_BLOCKS", "RECOGNITION", "ADJACENCY");
        for (var rule : result.getRuleResults()) {
            if (rule == null || rule.getRuleId() == null || !ids.add(rule.getRuleId())
                    || rule.getRuleType() == null || !types.contains(rule.getRuleType())
                    || !Boolean.TRUE.equals(rule.getRequired())) throw invalid();
            switch (rule.getStatus() == null ? "" : rule.getStatus()) {
                case "PASS" -> passed++;
                case "FAIL" -> failed++;
                case "UNKNOWN" -> unknown++;
                default -> throw invalid();
            }
        }
        if (!ids.containsAll(Set.of("configuration", "capture", "unauthorized", "extra-occurrences", "recognition"))) throw invalid();
        if (snapshot.getProducts() == null) throw invalid();
        for (var block : snapshot.getProducts()) {
            if (!ids.contains("placement:" + block.getPlanogramProductId())
                    || !ids.contains("facing:" + block.getPlanogramProductId())
                    || !ids.contains("presence:" + block.getProductId())) throw invalid();
        }
        var frozenBlocks = new java.util.HashMap<String, InspectionSnapshot.ProductBlockSnapshot>();
        for (var block : snapshot.getProducts()) frozenBlocks.put(block.getPlanogramProductId(), block);
        Set<String> seenBlocks = new HashSet<>();
        for (var block : result.getExpectedBlocks()) {
            var frozen = frozenBlocks.get(block.getExpectedBlockId());
            if (frozen == null || !seenBlocks.add(block.getExpectedBlockId())
                    || !Objects.equals(frozen.getProductId(), block.getProductId())
                    || !Objects.equals(frozen.getExpectedRow(), block.getExpectedRow())
                    || !Objects.equals(frozen.getExpectedOrder(), block.getExpectedOrder())
                    || !Objects.equals(frozen.getExpectedQuantity(), block.getExpectedQuantity())) throw invalid();
        }
        if (seenBlocks.size() != frozenBlocks.size()) throw invalid();
        String decision = failed > 0 ? "FAIL" : unknown > 0 ? "REVIEW_REQUIRED" : "PASS";
        double coverage = 100.0 * (passed + failed) / (passed + failed + unknown);
        if (!decision.equals(result.getDecision()) || !Objects.equals(unknown > 0, result.getReviewRequired())
                || result.getEvaluationCoverage() == null || !Double.isFinite(result.getEvaluationCoverage())
                || Math.abs(coverage - result.getEvaluationCoverage()) > 0.000001) throw invalid();
        Double score = result.getPlanogramComplianceScore();
        boolean available = "AVAILABLE".equals(result.getPlanogramComplianceStatus());
        if (!available && !"UNAVAILABLE".equals(result.getPlanogramComplianceStatus())) throw invalid();
        if (!Objects.equals(score, request.getTotalComplianceScore()) || (!available && score != null)) throw invalid();
        boolean verified = "VERIFIED".equals(result.getCaptureCoverage());
        if (!verified && !"UNVERIFIED".equals(result.getCaptureCoverage())) throw invalid();
        var evidence = snapshot.getCaptureEvidence();
        if (verified && (evidence == null || !Boolean.TRUE.equals(evidence.getFullShelfConfirmed())
                || !"INSPECTOR_CONFIRMATION".equals(evidence.getSource())
                || evidence.getConfirmedBy() == null || evidence.getConfirmedAt() == null)) throw invalid();
        if (available && (!verified || unknown > 0 || score == null || !Double.isFinite(score) || score < 0 || score > 100
                || result.getExpectedFacings() == null || result.getExpectedFacings() <= 0
                || result.getCorrectFacings() == null || result.getCorrectFacings() < 0
                || result.getCorrectFacings() > result.getExpectedFacings()
                || Math.abs(score - 100.0 * result.getCorrectFacings() / result.getExpectedFacings()) > 0.000001)) throw invalid();
        if (available) {
            long expectedTotal = snapshot.getProducts().stream().mapToLong(b -> b.getExpectedQuantity() == null ? 0 : b.getExpectedQuantity()).sum();
            if (expectedTotal != result.getExpectedFacings()) throw invalid();
            var observed = new java.util.HashMap<String, com.planogram.planogrambackend.inspection.document.embedded.ComplianceResult.ObservedBlockResult>();
            for (var block : result.getObservedBlocks()) {
                if (block.getObservedBlockId() == null || observed.put(block.getObservedBlockId(), block) != null
                        || block.getActualQuantity() == null || block.getActualQuantity() <= 0
                        || block.getObjectIds() == null || block.getObjectIds().size() != block.getActualQuantity()) throw invalid();
            }
            long correctTotal = 0;
            Set<String> matched = new HashSet<>();
            for (var block : result.getExpectedBlocks()) {
                if (block.getExpectedQuantity() == null || block.getExpectedQuantity() <= 0) throw invalid();
                if ("CORRECT".equals(block.getStatus())) {
                    var found = observed.get(block.getMatchedObservedBlockId());
                    if (found == null || !matched.add(found.getObservedBlockId())
                            || !Objects.equals(block.getProductId(), found.getProductId())) throw invalid();
                    correctTotal += Math.min(block.getExpectedQuantity(), found.getActualQuantity());
                }
            }
            if (correctTotal != result.getCorrectFacings()) throw invalid();
        }
        if ("PASS".equals(decision) && (!available || score != 100.0)) throw invalid();
    }
    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid evidence audit snapshot");
    }
}
