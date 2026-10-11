# RetailVision P0-AI-E2E Report

Date: 2026-10-10

## Decision

| Area | Result | Evidence |
|---|---|---|
| Technical AI pipeline | PASS | Real MariaDB, MongoDB, Kafka, MinIO, backend, worker, YOLO, and DINOv2 completed an inspection end to end |
| Recognition accuracy/quality | PARTIAL | Real inference returned ProductID and similarity, but the single unlabeled fixture is not an accuracy benchmark |
| Business compliance logic | PARTIAL | Existing quantity/presence comparator ran; authoritative block/placement comparison remains unavailable by design |
| Frontend integration | PARTIAL | Production build and result API passed; browser rendering was NOT RUN because no in-app browser was available |

P0-AI-E2E is therefore **PARTIAL**, without weakening recognition thresholds or
claiming a combined E2E PASS. The technical gate that kept P0-002B2B open is
closed: real embedding generation, persistence, candidate loading, recognition,
and callback persistence all passed.

## 1. Infrastructure

The isolated environment used dedicated `p0-ai-e2e-*` containers, network, and
volumes. It imported the unchanged canonical SQL and did not use or modify the
legacy MariaDB, MongoDB history, or MinIO objects.

| Component | Result | Version/configuration |
|---|---|---|
| MariaDB | PASS | 11.4; all 13 canonical tables; Hibernate `validate` passed |
| MongoDB | PASS | 8; isolated `retailvision_e2e` database |
| Kafka | PASS | Separate embedding and inspection topics; consumed test messages with zero lag after recovery |
| MinIO | PASS | Isolated private bucket; 5 objects at final inventory |
| Spring Boot backend | PASS | Clean compile and real API flow |
| Python worker | PASS | Python 3.12 virtual environment; real callbacks and persistence |
| YOLO | PASS | Local `sku110k-yolo11-n640.pt`, 15,914,081 bytes |
| DINOv2 | PASS | Cached `dinov2_vits14`, version `main`, 384-dimensional normalized vectors |
| React/Vite | PARTIAL | Production build passed; visual browser verification not available |

No credential value is included in this report. All dedicated Docker
containers, volumes, and the network were removed after verification. The
untracked local `.venv-ai-e2e` and temporary crop directory may remain because
the execution policy rejected recursive local-directory deletion.

## 2. Files changed in P0-AI-E2E

- `inspection/dto/request/InspectionRequestEvent.java` moved to the physical
  package path `inspection/dto/event/InspectionRequestEvent.java`.
- `SecurityConfig.java` and `StoreController.java`: tenant Store create/update
  are ADMIN operations; SYSTEM_ADMIN retains explicit global read and receives
  no implicit tenant.
- `ProductImageServiceImpl.java` and `ProductEmbeddingServiceImpl.java`: audit
  fields now use canonical authenticated `UserID`, not username.
- `ProductImageServiceTest.java`, `ProductEmbeddingServiceTest.java`, and the new
  `StoreMutationSecurityTest.java`: regression coverage for canonical actor IDs
  and Store HTTP authorization.
- This report, Implementation Plan, Feature Audit, and Authorization Matrix.

The canonical schema, YOLO/DINOv2 algorithms, comparator, training code, and
legacy migration artifacts were not changed.

## 3. Test data

- Seeded only the missing bootstrap fixtures: Organization `org-e2e-ai` and an
  ADMIN user. Login then used the real authentication/session flow.
- Created Store `33e47b69-cc8a-467f-bb9d-098e8b7f547d`, Product
  `8003a00d-5ad7-448f-9d66-e88a03dc8066` (`E2E-SKU-001`), and Planogram
  `6e60ee24-6a7c-4209-ab85-21aa7f1aa4c6` through authenticated APIs.
- Used `data/processed/SKU110K/images/test/test_0.jpg` as the real shelf image.
  Three YOLO detections from that image were cropped into reference images;
  detector confidences were 0.848871, 0.841627, and 0.837825.
- The Planogram contained one 1-based block for the test Product with expected
  quantity 1. This is a pipeline fixture, not labeled recognition ground truth.

## 4. Embedding lifecycle

1. Three real reference images were uploaded through the Product API and stored
   in MinIO with canonical ProductImage metadata.
2. Three PROCESSING embedding rows and three Kafka jobs were created.
3. The worker downloaded protected images and ran real DINOv2 inference.
4. All three rows became READY with contract:
   `dinov2_vits14` / `main` / `IMAGE_FEATURE` /
   `dinov2-default-224-v1` / dimension 384.
5. Disabling one reference image changed both image and embedding to INACTIVE,
   cleared its vector, and immediately reduced the uncached candidate response
   from three to two images while retaining two references for the Product.

Final MariaDB inventory was 3 ProductImages (2 ACTIVE, 1 INACTIVE) and 3
embeddings (2 READY, 1 INACTIVE). `CreatedBy` was the canonical UserID.

## 5. Candidate loading and recognition

- The actual worker client fetched only active, READY candidates for the
  authenticated Organization and exact model/version/type/preprocessing
  contract: 1 Product and initially 3 reference images.
- READY vectors were loaded from MariaDB through the backend API; reference
  embeddings were not recomputed during inspection.
- A wrong AI callback secret returned HTTP 401.
- The real shelf inspection produced 140 YOLO detections. Twenty-two matched
  the test Product and 118 remained UNKNOWN at the configured threshold.
- Observed recognized similarities ranged above threshold, including 0.986328
  for the strongest shown match. The persisted recognition score was 15.7143%.

This demonstrates functional recognition but not acceptable model accuracy.
The references were crops from one shelf image and the test has no labeled
ground-truth set, so precision/recall and false-positive rates are unresolved.

## 6. Inspection and persistence

Main session `87609b2c-1819-4b83-a916-6083a87f90c1` completed in 17,688 ms.
MongoDB retained the exact Organization/User/Store/Planogram context, original
image dimensions 2448 x 3264, bounding boxes, confidences, ProductIDs,
similarities, compliance data, and model version
`YOLO11n-SKU110K-640-DINOv2-Cosine-compliance-v1`.

The backend result API returned HTTP 200 and the persisted detections and
compliance result. The existing comparator reported:

- quantity score 100, expected 1, matched 1, missing 0;
- 21 excess recognized objects and 118 unknown objects;
- `placementStatus = UNAVAILABLE` and no total placement-aware compliance
  score, consistent with the intentionally deferred Block Comparator.

The result DTO does not currently expose persisted AI model version or
processing time; this is an API observability gap, not a persistence failure.

## 7. Failure and recovery checks

| Scenario | Result |
|---|---|
| Invalid file advertised as JPEG | PASS: media preflight rejected it with HTTP 415 before enqueue |
| Missing MinIO inspection object | PASS: session `38f8dfbd-398a-47d0-a87f-b884493566d5` became FAILED with backend HTTP 404 reason |
| Worker unavailable | PASS: session stayed PENDING and Kafka lag became 1; after restart the same job completed and lag returned to 0 |
| Wrong worker secret | PASS: HTTP 401 |
| Similarity below threshold | PASS: detection remains UNKNOWN inside a COMPLETED session, distinct from system failure |
| Inactive reference | PASS: excluded on the next uncached candidate request |
| DINOv2 unavailable | NOT RUN destructively; successful real load/inference was verified |
| Kafka broker unavailable | NOT RUN destructively; worker-unavailable retention/recovery was verified instead |
| Live wrong-Organization candidate request | NOT RUN; organization filtering and callback authorization remain covered by backend tests |
| Model-version mismatch | Verified by exact-contract query/unit coverage; no destructive live model reconfiguration performed |

MongoDB final inventory contained 3 AnalysisSessions: 2 COMPLETED and 1 FAILED.
No message was lost during the worker outage.

## 8. Test results

| Test | Result |
|---|---|
| Clean backend compile | PASS |
| Full backend suite with disposable service configuration | PASS: 254 run, 0 failures/errors, 6 profile-gated MariaDB tests skipped |
| Store HTTP authorization regression | PASS: 3/3 |
| Focused image/embedding/Store ownership tests | PASS: 18/18 |
| Canonical SchemaContractTest | PASS: 3/3 |
| Hibernate validation against MariaDB 11.4 | PASS |
| Python worker suite | PASS: 65/65 |
| YOLO real-model smoke | PASS: 129 detections on the selected image |
| DINOv2 real-model smoke | PASS: normalized 384-dimensional vector |
| Real embedding + inspection pipeline | PASS |
| Frontend production build | PASS: 1,898 modules |
| Browser/manual frontend rendering | NOT RUN: the in-app browser provider reported no available browser |
| `git diff --check` | PASS; line-ending warnings only |

The first unconfigured full Maven invocation failed only because it loaded the
local `.env` while the corresponding source database was intentionally stopped.
The repeated suite with explicit disposable endpoints passed.

## 9. Remaining blockers and recommendation

- Run the Products/Planograms/Analyze/Results flow in a real browser and verify
  polling, protected image display, bounding boxes, and labels visually.
- Build a labeled, representative multi-SKU shelf dataset before evaluating
  recognition quality or selecting a production threshold.
- P3-002 still needs deterministic block/row/order compliance semantics.
- P3-003 should define immutable history/snapshot guarantees and expose useful
  processing/model metadata through the result contract.
- P0-007 should turn the successfully rehearsed service set into a complete,
  secret-safe local deployment definition with health checks.

Recommendation: **GO for continued technical integration and P0-002B2B
closure; NO-GO for accuracy acceptance or production rollout**. Legacy cutover
remains independently NO-GO and was not part of this run.
