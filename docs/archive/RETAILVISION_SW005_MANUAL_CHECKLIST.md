> Historical record: describes an earlier implementation stage. Status, test counts
> and feature availability are not verification of the current source. See
> [the refactoring record](../REFACTORING_PLAN.md) for current checks.

# RetailVision SW-005 Manual Browser Checklist

Status: **NOT RUN** (computer-use reported no available app or browser on
2026-10-12).

Use canonical development services and a non-production test image. Do not
reset databases or persistent volumes.

1. Sign in as an operational user and open `/analyze`.
2. Verify only active accessible Stores appear. Select a Store and confirm only
   its ACTIVE Planograms whose `ValidFrom`/`ValidTo` include today appear.
3. Open `/analyze?planogramId=<inactive-or-expired-id>` and verify the unavailable
   explanation appears rather than selecting that Planogram.
4. Select an unsupported file and an image larger than 1 MiB. Confirm no upload
   request is sent and an inline validation message appears.
5. Select a valid JPEG/PNG/GIF/BMP at most 1 MiB. Confirm the uncropped preview,
   file name, and size appear.
6. Double-click **Start Inspection**. Verify one media upload and one Inspection
   creation request are sent, then the URL becomes `/processing/<session-id>`.
7. Simulate an API rejection after upload. Confirm the selected preview remains
   and retry reuses the already uploaded media URL instead of uploading again.
   For an ambiguous network failure during session creation, verify the UI tells
   the user to check History before retrying because create idempotency is not
   implemented yet.
8. Deactivate or expire the selected Planogram before submitting. Confirm the
   backend rejection is explained and no success/navigation is shown.
9. On Processing, verify displayed status matches the Inspection GET response.
   In the current worker flow this may move directly PENDING to COMPLETED/FAILED;
   PROCESSING must never be displayed unless returned by the backend.
10. Confirm status GET requests are sequential, approximately three seconds
    apart, and stop after COMPLETED or FAILED.
11. Refresh `/processing/<session-id>` and verify it resumes the same session
    without creating or republishing an Inspection.
12. Temporarily stop the backend during polling. Confirm a connection error and
    **Try loading status again** appear; restore it and retry.
13. Leave a session PENDING for over one minute. Confirm guidance appears but the
    UI does not mark it FAILED.
14. For FAILED, verify the safe failure reason appears, polling stops, and only
    starting a new Inspection is offered—no silent job retry.
15. For COMPLETED, verify navigation to `/results/<session-id>`, refresh Results,
    then open the same session from History.
16. Verify a FAILED session never renders the completed Results layout and
    UNKNOWN/UNAVAILABLE values retain their existing Results v2 semantics.

Record no passwords, JWTs, worker secrets, or private object URLs in evidence.
