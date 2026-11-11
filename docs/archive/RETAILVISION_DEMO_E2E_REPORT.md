> Historical record. Feature status and PASS counts describe the source at the
> recorded date. See [the current review](../FINAL_REVIEW.md) for this working tree.

# RetailVision MVP Demo E2E Report

Date: 2026-10-11
Environment: persistent local development stack
Overall status: **PARTIAL**

The real API/data/AI pipeline is operational end to end. Browser automation was
not available in this session, and the selected shelf image has no labeled
placement ground truth. Therefore this report records a technical E2E pass but
does not claim browser-rendering or placement-accuracy pass.

## 1. Service status

| Service | Status | Evidence |
|---|---|---|
| Canonical MariaDB | PASS | Existing healthy `retailvision-mariadb-canonical`; 13 canonical tables; Hibernate `ddl-auto=validate` completed during backend startup |
| MongoDB dev | PASS | Existing healthy `retailvision-mongodb-dev`; new AnalysisSession and snapshot persisted in `retailvision_dev` |
| Kafka | PASS | Existing broker reused; dev inspection and embedding topics consumed; final consumer-group lag 0 |
| MinIO | PASS | Existing service reused; health endpoint returned 200; both reference images and the inspection image returned 200 through authenticated media URLs |
| Backend | PASS | Started on `http://127.0.0.1:8080`; seeded ADMIN login and authenticated APIs worked |
| AI Worker | PASS | Real YOLO and DINOv2 models loaded; one active Kafka consumer member owned both dev topic partitions |
| Frontend | PASS (availability/build) | Vite returned 200 on `http://127.0.0.1:5173`; lint and production build passed |
| Browser automation | NOT RUN | The in-app browser provider exposed no browser instance; no screenshots were captured |

No database, volume, legacy source, or canonical schema was recreated or
deleted. The environment used only the canonical MariaDB connection and the dev
MongoDB/Kafka topics.

## 2. Test data and identifiers

| Resource | Identifier |
|---|---|
| Organization | `org-local-dev` |
| Store | `store-local-demo` |
| SKU | `DEMO-E2E-20261011-01` |
| Product | `d0231fb4-061c-48f1-bdcd-653e8bc9c63b` |
| Product image 1 / thumbnail | `b2831a2c-81e5-48c3-93ed-e9b643f20677` |
| Product image 2 | `d12d6b34-85ab-4bf5-9a13-79b8867fee12` |
| Embedding 1 | `339ed042-24a0-4535-9110-0e6891f1f0af` |
| Embedding 2 | `5b4fda2b-d7a8-4e83-8e38-34f11cccf170` |
| Planogram code | `DEMO-E2E-20261011-01` |
| Planogram | `95c1aaa1-c615-4fae-a01b-b3682e1e404c` |
| Inspection session | `886db744-7cae-4813-abbe-d1027100d9b2` |

The new Planogram contains three blocks over two 1-based shelf rows. The new
Product appears at row/order `1/1` with quantity 1 and again at `2/1` with
quantity 3. Existing Product `465ece86-a191-41ae-be89-fe2c73f17ac3`
appears at `1/2` with quantity 1.

## 3. Business-flow checkpoints

| Checkpoint | Status | Verification |
|---|---|---|
| Seeded ADMIN login | PASS | JWT-authenticated login returned ADMIN scoped to `org-local-dev` |
| Create Product | PASS | Product was created through the Product API and read back from Catalog; direct MariaDB row has the expected organization, SKU, and active status |
| Multi-reference upload | PASS | Two real JPEG files were uploaded; both ACTIVE media URLs returned HTTP 200 |
| Select thumbnail | PASS | Canonical Product thumbnail points to the selected first ProductImage object |
| Embedding lifecycle | PASS | Both persisted jobs changed from PROCESSING to READY using `dinov2_vits14`, version `main`, dimension 384 |
| Create Planogram | PASS | API created a Store-owned Planogram with two rows and three ordered blocks |
| Save/reload layout | PASS | API and direct MariaDB reads returned the same ProductID, ExpectedRow, ExpectedOrder, and ExpectedQuantity values |
| Edit Planogram | PASS | Name and row-2 quantity update persisted; the final name was restored to `MVP Demo E2E Planogram Edited` after snapshot testing |
| Visual Planogram preview | NOT RUN | Browser instance unavailable; persistence and preview input contract passed through API |
| Upload shelf image | PASS | `test_1.jpg` was uploaded to managed inspection media and returned HTTP 200 through authenticated access |
| Create snapshot before work | PASS | MongoDB contains `inspection-snapshot-v1` captured at session creation with Store, Planogram, and three Product block snapshots |
| Kafka publish/consume | PASS | Worker consumed the new request; final offsets equaled log-end offsets on both dev topics |
| YOLO + DINOv2 | PASS | Worker produced 118 detections, confidence, similarity, and complete bounding boxes |
| Comparator v2 | PASS | Persisted model `block-compliance-v2`, comparator `2.0.0`, and AVAILABLE block result |
| Callback and completion | PASS | Session reached COMPLETED and was persisted by the worker callback |
| Results API | PASS | Detail API returned snapshot, 118 detections, block snapshot, scores, and media reference |
| Results visual interactions | NOT RUN | Bounding-box alignment, block-click highlighting, and rendered status colors require manual browser verification |
| History list/filter | PASS | Store + Planogram + COMPLETED filters returned the session; Store-only and status-only filters also behaved correctly |
| History pagination/order | PASS | Size-1 pages returned distinct sessions in descending creation order |
| History to Results navigation | NOT RUN | Route/data contracts exist, but browser click-through was not executed |
| Snapshot immutability | PASS | Current Planogram was temporarily renamed; detail and History retained the original snapshot name, then the current Planogram was restored |

## 4. Inspection result

| Metric | Value |
|---|---|
| Status | `COMPLETED` |
| Processing time | 12,575 ms |
| AI model version | `YOLO11n-SKU110K-640-DINOv2-Cosine-block-compliance-v2` |
| Comparator model/version | `block-compliance-v2` / `2.0.0` |
| Total detections | 118 |
| Recognized Product IDs | 0 |
| UNKNOWN detections | 118 |
| Expected / observed / matched blocks | 3 / 9 / 0 |
| Correct / missing / misplaced / extra blocks | 0 / 3 / 0 / 0 |
| Block compliance status / score | `AVAILABLE` / 0.0 |
| Quantity score | 0.0 |
| Original image | Present and readable through protected media API |
| Annotated image | Not produced; P3-004 remains TODO |

The chosen image verifies the transport, inference, persistence, and comparator
contracts. It does not provide valid placement ground truth for the authored
Planogram, so the 0.0 score must not be interpreted as a calibrated accuracy
measurement or a demo-quality benchmark.

## 5. API and MongoDB consistency

- The Results API and History list returned the same comparator version and
  block score.
- MongoDB stored the immutable snapshot, terminal status, model/comparator
  versions, 118 detections, and 12,575 ms processing duration.
- Editing mutable Planogram metadata after completion did not change the
  snapshot name in either detail or History.
- The original image is stored as a managed relative media reference and is
  accessible only through the authenticated backend media route.
- No callback payload was mocked and no completed result was recomputed.

## 6. Critical bug fixed

Hibernate 7 emitted driver-provided JDBC connection metadata at INFO during
startup. That metadata can include credentials. Backend logging now raises
`org.hibernate.orm.connections.pooling` to WARN, and a fresh startup confirmed
that the credential-bearing connection metadata is no longer printed. No secret
value is included in this report.

## 7. Automated verification

| Command/check | Result |
|---|---|
| Backend full suite with local `.env` loaded | PASS: 272 tests, 0 failures, 0 errors, 6 conditional skips |
| AI Worker unit suite | PASS: 69/69 |
| Frontend lint | PASS |
| Frontend production build | PASS |
| Hibernate validation against running canonical MariaDB | PASS during backend startup |
| Destructive MariaDB integration fixture suite | NOT RUN: it deletes table contents in setup and is intentionally excluded from this persistent environment |
| Browser UI E2E | NOT RUN: no browser instance available |
| `git diff --check` | Recorded after documentation update |

The first direct Maven invocation did not export `.env` values and failed only
`contextLoads` because the host placeholder remained unresolved. Re-running
through the same environment-loading convention as local startup produced the
authoritative 272-test pass above.

## 8. Remaining blockers

1. Browser-level visual verification and screenshots remain outstanding.
2. A labeled shelf image matching the authored demo layout is required before
   claiming recognition or placement accuracy.
3. The worker does not yet produce a protected annotated image; Results must use
   its existing client-side overlay fallback until P3-004 is implemented.
4. Brand and Category seed lists are empty in this local environment. They are
   nullable in the canonical Product contract, so this did not block the flow,
   but seeded global catalog values would improve the presentation.

## 9. Exact manual demo instructions

1. Keep the canonical MariaDB, dev MongoDB, Kafka, and MinIO containers running.
2. Start the backend with
   `powershell -ExecutionPolicy Bypass -File scripts/local-dev/Start-RetailVisionBackend.ps1`.
3. Start exactly one worker with
   `powershell -ExecutionPolicy Bypass -File scripts/local-dev/Start-RetailVisionWorker.ps1`.
4. Start the frontend with
   `powershell -ExecutionPolicy Bypass -File scripts/local-dev/Start-RetailVisionFrontend.ps1`, then open
   `http://127.0.0.1:5173/`.
5. Sign in with the seeded ADMIN credentials from the local ignored backend
   `.env` at `http://127.0.0.1:5173/login`; do not paste credentials into logs
   or screenshots.
6. Open Product Catalog at `http://127.0.0.1:5173/products` and confirm SKU
   `DEMO-E2E-20261011-01` is active, has
   two reference images, the intended thumbnail, and READY recognition state.
7. Open `http://127.0.0.1:5173/planograms` and load code
   `DEMO-E2E-20261011-01`. Confirm two
   shelves, orders `1/1`, `1/2`, `2/1`, quantities `1`, `1`, `3`, and the
   repeated SKU block. Exercise Preview and Edit, then reload the page.
8. Open `http://127.0.0.1:5173/analyze`, select
   `RetailVision Local Demo Store` and the demo Planogram, upload a suitable
   shelf image, and submit once. Expect PENDING or PROCESSING followed by
   COMPLETED without refreshing database state manually.
9. On `/results/{sessionId}`, verify the original image, overlay alignment, labels,
   confidence/similarity separation, block counters, quantity KPI, limitations,
   and block-card-to-box highlight. A missing annotated server image is expected
   until P3-004; the client overlay must remain usable.
10. Refresh Results and confirm the same persisted values remain.
11. Open `http://127.0.0.1:5173/history`, filter by Store, Planogram, and
    COMPLETED, change pages, then click the session to return to Results. Null
    or unavailable scores must not render as 0%; this verified session
    legitimately has AVAILABLE score 0.0.
12. For a snapshot demonstration, note the historical Planogram name, edit the
    current demo Planogram name, reopen History/Results, and confirm the
    historical name and score do not change. Restore the current name afterward.

## 10. Decision

**Technical API/data/AI E2E: PASS.**
**Combined browser and placement-accuracy E2E: PARTIAL.**

The system is suitable for a controlled technical demo. A presenter should run
the manual visual checklist and use a labeled, matching shelf image before
claiming a business-quality compliance result.
