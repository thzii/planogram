package com.planogram.planogrambackend.inspection.service;

import com.planogram.planogrambackend.inspection.document.embedded.InspectionSnapshot.CaptureEvidence;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class AuditSnapshotValidatorTest {
    private CaptureEvidence evidence(String timestamp) {
        return new CaptureEvidence(false, false, "INSPECTOR_CONFIRMATION", "user-alpha-admin", Instant.parse(timestamp));
    }
    @Test void acceptsMongoMillisecondRoundTrip() {
        assertTrue(AuditSnapshotValidator.sameCaptureEvidence(evidence("2026-11-27T14:38:40.172Z"), evidence("2026-11-27T14:38:40.172928794Z")));
    }
    @Test void rejectsDifferentMillisecond() {
        assertFalse(AuditSnapshotValidator.sameCaptureEvidence(evidence("2026-11-27T14:38:40.172Z"), evidence("2026-11-27T14:38:40.173Z")));
    }
    @Test void rejectsChangedEvidence() {
        var frozen = evidence("2026-11-27T14:38:40.172Z");
        var returned = evidence("2026-11-27T14:38:40.172Z");
        returned.setConfirmedBy("someone-else");
        assertFalse(AuditSnapshotValidator.sameCaptureEvidence(frozen, returned));
        returned.setConfirmedBy(frozen.getConfirmedBy());
        returned.setFullShelfConfirmed(true);
        assertFalse(AuditSnapshotValidator.sameCaptureEvidence(frozen, returned));
        assertFalse(AuditSnapshotValidator.sameCaptureEvidence(frozen, null));
    }
}
