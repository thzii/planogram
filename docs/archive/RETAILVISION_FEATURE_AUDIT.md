> Historical record. Feature status and PASS counts describe the source at the
> recorded date. See [the current review](../FINAL_REVIEW.md) for this working tree.

# RetailVision Feature Audit

> Historical roadmap/audit dated 2026-10-12. Feature status and verification counts
> below are preserved as evidence of that stage. Current source cleanup and
> checks are tracked in [REFACTORING_PLAN.md](../REFACTORING_PLAN.md).

Audit date: 2026-10-12

## Scope and architecture

The repository contains a React 19/Vite SPA, a Spring Boot 4 backend, and a
Python AI worker. MariaDB stores identity, catalog, store, and planogram data.
MongoDB stores planogram configuration and inspection documents. Kafka carries
inspection requests, and MinIO stores private product/inspection images. The AI
worker uses a YOLO SKU-110K detector, DINOv2 embeddings, and cosine matching.

The canonical MariaDB contract is `backend/planogram-backend/database/schema.sql`.
It contains the 13 requested tables. The root SQL dump and most JPA mappings are
legacy. There is no Flyway or Liquibase runner.

Status meanings: **DONE** = implemented and verified; **PARTIAL** = present but
incomplete/not end-to-end; **MISSING** = absent; **BROKEN** = implementation is
incompatible with the current schema or otherwise cannot work; **UNKNOWN** =
insufficient evidence.

## Feature matrix

| Feature | Backend | Frontend | Database | Tests | Status | Evidence |
|---|---|---|---|---|---|---|
| Canonical database schema | Clean-install DDL only | N/A | All 13 requested tables | Contract test added | DONE | `database/schema.sql`; `SchemaContractTest` |
| Safe schema startup | Hibernate validates and never mutates DDL | N/A | Manual schema execution | Contract test | DONE | `application.yaml` uses `ddl-auto: validate` |
| Legacy-to-new data migration | Guarded scripts migrate resolved rows; P0-006B adds a 55-row exception manifest and correct sentinel/history handling | N/A | Local MariaDB/MinIO and Mongo sources remain untouched; canonical schema unchanged | Fresh relational rehearsal idempotent; Hibernate/backend pass; media/security gates remain | PARTIAL | P0-006A/B DONE but cutover NO-GO; [`migration/RETAILVISION_P0_006B_FINAL_REHEARSAL_REPORT.md`](../migration/RETAILVISION_P0_006B_FINAL_REHEARSAL_REPORT.md) |
| ORM compatibility with new schema | Runtime JPA inventory is limited to 12 entities backed by canonical tables; SubCategory, relational competitor, and OrganizationUsage mappings/repositories are isolated | N/A | Repository canonical schema contains 13 tables; only `organization_registration` intentionally has no runtime entity | Mapping/schema/isolation tests and live MariaDB Hibernate validation pass | DONE | P0-DB-VERIFY validated the unchanged canonical SQL on MariaDB 11.4 |
| Register organization | No controller/service | Public registration route explicitly reports unavailable; mock submission and fake success were removed | `organization_registration` exists | Frontend lint/build | MISSING | `Unavailable.tsx`; no organization controller or registration workflow |
| Create first organization admin | No bootstrap/approval flow | No real flow | Tables can represent it | None | MISSING | Only `UserService.createUser`, which requires an existing ADMIN |
| Login | Password authentication validates active user/organization and persists a hashed canonical session before issuing tokens | Login calls unchanged `/api/auth/login`; SYSTEM_ADMIN nullable OrgID is accepted | `user_session` stores one row per login; no refresh state remains on `user` | Unit and live MariaDB lifecycle tests pass | DONE | Raw refresh token is absent from storage; active tenant state is revalidated |
| Logout | Revokes only the session selected by the refresh cookie, records `RevokedAt`, and clears the cookie idempotently | AuthProvider calls unchanged logout contract | Session history is retained | Unit and live MariaDB multi-device tests pass | DONE | Access JWT remains valid until expiry, subject to current-user validation |
| Refresh/session management | Opaque high-entropy token is hashed for lookup, rotated on the locked session row, and revalidates current user/org/role | Axios single-flight refresh and 401 handling remain in place | Unique `RefreshTokenHash`; multiple sessions per User | Rotation/replay/expiry/revocation plus ten real concurrent repetitions pass | DONE | `PESSIMISTIC_WRITE` serializes rotation; a MariaDB deadlock victim is rejected fail-closed with 401 |
| Change password | No endpoint/service | No screen | Can update `PasswordHash` | None | MISSING | No matching route or method |
| Organization profile | Repository/entity only | No screen | `organization` supports profile fields | None | MISSING | `OrganizationRepository` has no service/controller |
| Create staff | ADMIN-scoped backend logic exists | No staff UI | `user` supports staff | Unit coverage absent; schema mismatch | PARTIAL | `POST /api/users`; `UserServiceImpl.createUser` |
| Update staff | Backend update exists | No staff UI | Supported by `user` | No focused tests | PARTIAL | `PUT /api/users/{id}` |
| Disable staff | Soft disable and legacy refresh revoke exist | No staff UI | `IsActive` exists | No focused tests | PARTIAL | `PATCH /api/users/{id}/status`; `DELETE /api/users/{id}` |
| List staff | Organization-filtered backend exists | No staff UI | `user.OrgID` exists | No focused tests | PARTIAL | `GET /api/users`; `findAllByOrgId` |
| Role-based authorization | Runtime endpoint matrix is explicit; JWT role and OrgID must match the active database user | ProtectedRoute gates selected pages | Role enum matches five roles | HTTP/service security matrix tests | DONE | `SecurityConfig`; `RETAILVISION_AUTHORIZATION_MATRIX.md`; TRIAL_USER intentionally denied pending policy |
| Standardized API errors | Validation/domain/security/resource/server failures return `code`, safe `message`, `timestamp`, `path`, and optional field errors; unexpected details remain server-side | Shared API error mapping distinguishes network, 401, 403, 404, 409/410, and 500 without displaying unsafe server details | N/A | Global advice, security filter, and business-conflict tests plus full regression | DONE | `GlobalExceptionHandler`; `SecurityErrorWriter`; `frontend/src/api/errors.ts`; SW-003 |
| Navigation hardening | Backend role policy is unchanged | Catch-all 404 and explicit unavailable registration/recovery pages exist; operational menus/routes match ADMIN/FIELD_AGENT/SALES_MANAGER policy, while mutation controls remain ADMIN-only | N/A | Frontend lint/build; browser checklist prepared | DONE | `App.tsx`; `Navbar.tsx`; `Unavailable.tsx`; `NotFound.tsx`; browser UI NOT RUN |
| Create/update/disable store | Create/update use JWT organization ownership and canonical validation; `IsActive` provides non-destructive deactivate/reactivate; DELETE is intentionally absent | ADMIN Store Management captures canonical fields, gives loading/error/success feedback, and supports create/detail/edit/status | `store.OrgID` mapped directly; no `StoreType` column or DTO field | Ownership, role-aware inactive access, duplicate code, cross-org and live canonical API checks; frontend lint/build | DONE | `/stores`; `StoreServiceImpl`; SW-001 |
| Assign staff to multiple stores | Entity, composite key, repository, and internal assignment service exist; no API yet | No UI | `user_store` mapped | Same/cross-organization service tests | PARTIAL | `UserStoreServiceImpl`; `UserStoreServiceTest` |
| List organization stores | ADMIN receives all own Stores for management, including inactive; FIELD_AGENT/SALES_MANAGER receive only active assigned Stores | Store Management exposes status; Planogram Builder and Inspection selectors continue filtering active Stores | Canonical `user_store` assignment table | Role/assignment/list tests plus live Store selector response verification | DONE | `StoreAccessService.getVisibleStores`; active operational access still uses `getAccessibleActiveStores`/`requireAccessibleStore` |
| Store-based access control | Central Store policy protects Store, Planogram, and Inspection operations | UI consumes already-filtered APIs | Active composite-key `user_store` assignment required for staff | Assigned/unassigned/cross-org/admin tests | DONE | `StoreAccessService`; P0-003 |
| Organization data isolation | JWT tenant is bound to the current user row; Product/media/Planogram/Inspection/worker paths use scoped ownership and parent checks | Token used consistently; frontend filtering is not trusted | Brand/Category are global; Product carries `OrgID`; Store owns Planogram | Cross-tenant, forged claim, parent mismatch, Store assignment and worker tests | DONE | P0-004 runtime matrix; missing Organization management remains a feature gap rather than an open tenant bypass |
| Create product | Service validates canonical fields, active global references, organization ownership, and scoped SKU uniqueness | ADMIN registration form captures canonical fields and retains the Product if later upload fails | Canonical Product columns mapped | Focused service tests and live canonical API creation pass | DONE | `/products/new`; `POST /api/products`; organization derives from JWT |
| Update product | Canonical fields/status update within authenticated organization; request validation and organization-scoped duplicate SKU conflict are explicit | Existing registration/setup route loads and edits SKU, name, Brand, Category, barcode, description and status without losing form data on failure | Canonical Product columns mapped | Update/reactivation/duplicate/cross-organization tests plus full backend regression | DONE | `PUT /api/products/{id}`; `/products/:id/setup`; SW-002 |
| Disable product | Full canonical update toggles `IsActive`; no hard delete; inactive Products are excluded from recognition and new Planogram blocks | Confirmation-backed deactivate/reactivate with persisted status and clear recognition-disabled state | `IsActive` exists; historical Mongo snapshots are untouched | Product lifecycle and Planogram inactive-occurrence compatibility tests | DONE | Existing Planogram blocks may be retained/edited/removed, but additional inactive occurrences are rejected |
| Product list/search/filter | Org-scoped list works; no backend search/filter | Client-side search and active/inactive filter; real recognition readiness; Manage Product links | Product ORM aligned | Ownership/list service tests, full backend regression, frontend lint/build | DONE | `GET /api/products`; server-side pagination/search remains a scalability enhancement rather than an SW-002 blocker |
| Manage brand/category | Organization users can read; only SYSTEM_ADMIN can create/update/delete global data | No management UI | Brand/Category are global and have no OrgID | Global catalog service, mapping, and HTTP policy tests | PARTIAL | Backend authorization is complete; disable/delete endpoints and UI remain P2-004 |
| Legacy SubCategory API | Routes remain visible but return HTTP 410 with migration guidance | No active consumer found | No canonical table or JPA mapping | Isolation and compatibility tests | PARTIAL | Product uses nullable CategoryID directly; remove DTO/routes after client deprecation window |
| Legacy competitor CRUD | Routes remain visible but return HTTP 410; Planogram responses preserve Mongo competitor IDs without fabricated relational fields | No active CRUD consumer found | IDs live in Mongo PlanogramConfig metadata | Isolation and Planogram metadata tests | PARTIAL | No canonical competitor master exists |
| Multiple product images | Canonical upload/list/detail/soft-disable APIs persist MinIO metadata and enforce Product organization ownership; disable retains the MinIO object and inactivates/clears persisted embedding data per the existing lifecycle | Product management validates/previews/uploads images, shows image and embedding states, and requires confirmation before disable | `product_image` mapped as source of reference-image data | Mapping/service/media tests plus full backend regression and frontend lint/build | DONE | `/products/{id}/setup`; disabling the final active image makes recognition unavailable without fabricating READY |
| Select thumbnail | Active canonical image sets Product ThumbnailURL/ObjectKey; disabling it clears the thumbnail without deleting storage; inactive images are rejected | ADMIN can select any active image, sees the current thumbnail, and cannot select an inactive image | Product thumbnail columns and image relation mapped | Backend thumbnail/disable lifecycle tests plus frontend build | DONE | `PUT /api/products/{productId}/images/{imageId}/thumbnail`; SW-002 |
| Generate reference embeddings | Upload creates one PROCESSING record and publishes a Kafka job after commit; worker downloads protected media, runs the configured recognizer, then reports READY/FAILED | N/A | Vector is stored once in canonical `EmbeddingData`; metadata contract is explicit | Java lifecycle tests plus real Kafka/MinIO/DINOv2 run pass | DONE | P0-AI-E2E persisted three real 384-dimensional READY vectors with the exact model contract |
| Embedding processing status | PROCESSING, READY, FAILED, INACTIVE and same-row retry are implemented; disabling an image clears and inactivates its embeddings | Per-image status auto-refreshes; FAILED exposes retry; Catalog shows READY only from actual persisted READY embeddings | Canonical unique tuple prevents duplicate model/preprocessing rows | Mapping/lifecycle/security tests plus live polling to two READY embeddings pass | DONE | Registration/resume UI; failure reason remains log-only because schema has no failure-reason column |
| Add SKU without full retraining | New active reference images enqueue embedding generation; inspections reuse stored vectors instead of recomputing thumbnails | Complete ADMIN Create -> multi-upload -> thumbnail -> READY -> Catalog flow | Product/image/embedding persistence aligned | Backend 34/34 focused tests, frontend lint/build, and live canonical flow pass | DONE | `RegisterProduct.tsx`; UI browser E2E NOT RUN because no browser instance was available |
| Organization-wide recognition pool | Worker requests all compatible READY embeddings for the authenticated organization; matching is independent of Planogram membership and uses MAX per Product across references | N/A | Repository filters active Product/image, exact model/version/type/preprocessing and OrgID | Repository/service isolation, matcher tests, and real multi-reference loading pass | DONE | Uncached candidate loading immediately excluded an inactivated reference image |
| Duplicate SKU prevention | Service and DB unique key are organization-scoped | N/A | `uq_product_org_sku` exists and is mapped | Same/different-organization service tests | DONE | `existsBySkuCodeAndOrgId`; `ProductServiceReferenceTest` |
| Create planogram | ADMIN or assigned FIELD_AGENT/SALES_MANAGER resolves Store access from authenticated identity, validates dates/code/blocks, and assigns audit fields | ADMIN Builder selects a Store, adds shelves and repeated SKU blocks, reorders them, and sends generated 1-based row/order values | Canonical Planogram mapping; no OrgID/BrandID | Mapping/security tests plus live multi-row create/reload smoke | DONE | `POST /api/planograms`; `/planograms/create`; MVP Planogram Builder |
| Update planogram | Organization-scoped update uses Store-derived ownership and canonical fields; SQL block replacement and Mongo config update share the service operation | ADMIN edit route hydrates persisted shelves and supports quantity/position edits, row moves, reorder and deletion | ORM aligned | Mutation/block/ownership tests plus live update/reload smoke | DONE | `PUT /api/planograms/{id}`; `/planograms/:id/edit` |
| List/filter planograms | `GET /api/planograms` supports combined Store/status/Code-or-Name filters after resolving accessible Store IDs from authenticated identity | Store/status/search controls render real API results and preserve detail/create/edit navigation | Ownership derives through Store | Combined filter, inaccessible Store, organization and role tests | DONE | No OrgID is accepted from the client; staff results remain assignment-scoped |
| Add/remove planogram products | Full update replaces blocks after organization/product/position validation | Builder preserves duplicate SKU blocks with stable client IDs and supports add/delete/move left/right/up/down | `planogram_product` permits repeated ProductID | Repeated-SKU, multi-row/order, collision, cross-org, and live persistence checks | DONE | `savePlanogramProducts`; ordered repository query |
| ExpectedQuantity | Canonical non-null/default-one mapping; service defaults null to one and rejects negative values | Builder edits per-block quantity; detail shelf preview displays it | Column exists and is non-null/default 1 | Java block tests and live update/reload smoke | DONE | Persistence/UX complete; quantity remains supplementary for future compliance |
| ExpectedRow | Canonical mapping; create/update requires a positive 1-based row | Builder derives row from shelf index and can move blocks between shelves | Nullable canonical column | Block validation, live reload, and wrong-row comparator tests | DONE | Comparator returns UNAVAILABLE when visible rows cannot be mapped reliably |
| ExpectedOrder | Canonical mapping; create/update requires positive 1-based order and unique row/order per Planogram | Builder derives order from left-to-right position after every reorder | Nullable canonical column | Multi-block/collision and order-inversion tests | DONE | Comparator v2 avoids cascade errors from missing/extra blocks |
| ExpectedPosition | Canonical 150-character mapping, stored and returned | Builder edits an optional per-block position note and detail returns it | Column exists | Mapping/service coverage plus live update/reload | DONE | Comparator does not interpret position text |
| Draft/active lifecycle | New records start DRAFT; explicit ADMIN transition endpoint enforces DRAFT→ACTIVE/INACTIVE, ACTIVE→INACTIVE/EXPIRED, INACTIVE→DRAFT/ACTIVE, EXPIRED→DRAFT; activation validates active Store, current dates, non-empty valid layout and active Products | Builder status is read-only; list/detail show confirmed actions; Analyze loads only ACTIVE records | Existing enum unchanged | Valid/invalid transition, empty layout, inactive Product, security and Inspection eligibility tests | DONE | DRAFT/INACTIVE are content-editable; EXPIRED requires ValidTo to have elapsed; no hard delete |
| Planogram preview | Response returns ordered canonical blocks and Mongo layout dimensions | Builder has a live shelf preview; detail reconstructs persisted shelves and ordered blocks | Mongo layout plus SQL items | Frontend build plus live save/reload verification | DONE | Visual preview is not a compliance result |
| Duplicate planogram | ADMIN endpoint copies Store/business metadata, Mongo layout metadata, and ordered SQL blocks into new IDs and DRAFT status | Form requests unique Code/Name then opens the existing Builder | No schema change; Store-scoped Code uniqueness retained | Repeated SKU, new IDs, duplicate Code, ownership and ADMIN-only HTTP tests | DONE | Inspection sessions/history are not queried or copied; inactive Product blocks remain visible but block activation |
| Validate product organization | Product lookup is scoped to the Organization owning the Planogram Store | N/A | Product is organization-owned | Cross-organization assignment rejection tests | DONE | `PlanogramServiceImpl.savePlanogramProducts` |
| Staff planogram store authorization | List/get/create/update are restricted to assigned Store IDs for FIELD_AGENT/SALES_MANAGER; ADMIN remains organization-wide | UI receives filtered results | Active `user_store` assignment | Service and real-security regression tests | DONE | `StoreAccessService`; `PlanogramServiceImpl` |
| Select store and planogram for inspection | Request includes both; backend verifies active accessible Store, Planogram/Store match, ACTIVE status and current validity | Analyze explicitly selects an active accessible Store and shows only its currently effective ACTIVE Planograms | Canonical direct Store ownership and active `user_store` policy | Inspection eligibility/authorization tests plus frontend lint/build | DONE | Backend remains authoritative if lifecycle changes after the options load |
| Upload shelf image | Authenticated upload enforces purpose/role, decodable image, 20M-pixel and 1 MiB limits | Analyze previews and validates JPEG/PNG/GIF/BMP at 1 MiB, locks submit, retains the file/media URL after retryable errors, and waits for session creation before navigation | URL stored in Mongo session | Media regression, focused Inspection tests and frontend lint/build | DONE | WebP was removed from the UI because it was not part of the backend decoder contract |
| Store image in object storage | Private MinIO bucket/key namespace and authenticated reads | MediaImage fetches protected blobs | MariaDB image tables not used for inspections | Extensive media tests | DONE | `MediaAccess`; `MinioServiceImpl`; `MediaImage.tsx` |
| Detect products | YOLO model inference exists | Processing UI polls | Inspection persisted in Mongo | Real-model smoke and full pipeline ran | PARTIAL | YOLO produced 140 detections in the E2E inspection; accuracy is not benchmarked |
| Crop detections | Bounds-safe crop exists | N/A | N/A | Pipeline tests | DONE | `AnalysisPipeline._crop_image` |
| Generate detected-object embeddings | DINOv2 batch extraction exists behind interface | N/A | Query embeddings are intentionally transient | Unit tests and real DINOv2 inference pass | DONE | `dinov2_vits14` generated normalized 384-dimensional reference and query vectors |
| Recognize SKU | Cosine matcher with configurable threshold and UNKNOWN result | Results display similarity/product | Results persist in Mongo | Matcher tests and real end-to-end recognition pass | PARTIAL | Integration is verified; one unlabeled fixture cannot establish recognition quality |
| Compare with planogram | `block-compliance-v2` compares distinct expected blocks against inferred shelf/SKU runs; v1 quantity metrics remain supplementary | Results renders persisted score/counters, shelf cards, detail rows, unmatched observations and limitations; it never recalculates compliance | Expected/observed/matched snapshots stored in Mongo result | 20 focused block cases, worker/backend regression, real-session API integration, frontend lint/build | PARTIAL | Comparator and Results UI DONE; labeled placement benchmark remains |
| CORRECT classification | Same ProductID and row with order preserved after non-cascading occurrence matching | Green shelf card/table status and linked detection box | Stored per expected/observed/matched block | Exact, missing/extra non-cascade and repeated-SKU tests | DONE | `block-compliance-v2` |
| MISPLACED classification | Same ProductID on wrong inferred row or participating in a same-row order inversion | Amber status; persisted explanation distinguishes wrong row from wrong order | Reason distinguishes row/order | Wrong-row and reordered-block tests | DONE | Does not infer placement when shelf mapping is uncertain |
| MISSING classification | Unmatched evaluatable expected block; missing embeddings produce UNAVAILABLE instead | Red expected block remains visible without a fabricated observed position | Stored per expected block and KPI | Missing, empty shelf and missing-embedding tests | DONE | Absence is not claimed when recognition evidence is unavailable |
| EXTRA classification | Unmatched recognized observed block retains its real ProductID | Separate unmatched-observed section and violet detection overlay | Stored per observed block and KPI | Wrong SKU, insertion and outside-Planogram tests | DONE | UNKNOWN remains separate from EXTRA |
| UNKNOWN classification | Matcher threshold creates UNKNOWN; comparator keeps it as an unknown observed run/object without assigning a SKU | Results display unknown detections | Persisted per detection/block KPI | Matcher/comparator tests | DONE | `CosineMatcher`; `compare_planogram` |
| Annotated result image | Callback can store result URL but worker never renders/uploads one | UI overlays boxes on original image | Mongo field exists | No generation test | PARTIAL | `worker.py` sends dimensions only; `Results.tsx` overlays client-side |
| Detailed inspection result | Session result endpoint returns frozen business input plus detections/KPIs/compliance snapshots | Results prefers snapshot Store/Planogram/Product labels and only uses mutable metadata fallback for legacy sessions | Mongo `ANALYSIS_SESSION` | Strong read/callback/snapshot tests plus frontend build | DONE | `GET /api/inspections/{sessionId}`; `Results.tsx` |
| Save inspection history | Creation persists versioned Store/Planogram/layout/Product-block input before Kafka publication; terminal callback appends result without replacing input | Snapshot metadata is rendered directly | Mongo remains the sole authority; no duplicate SQL history | Lifecycle/mutation/idempotency/v1/v2 regressions | DONE | `inspection-snapshot-v1`; P3-003 |
| Retrieve inspection history | Paginated lightweight Mongo projection supports Store/Planogram/status/date combinations with stable created/session ordering and tenant/store-scoped counts | Real History list, filters, pagination, lifecycle states, errors/empty/loading, and Results navigation; URL retains applied filters/page | Mongo `ANALYSIS_SESSION`; snapshot-v1 metadata is authoritative, legacy labels remain missing | Query/service/HTTP authorization tests, full backend regression, frontend lint/build, live local Mongo/API verification; browser UI NOT RUN | DONE | `GET /api/inspections`; P3-005 |
| AI worker failure handling | FAILED callback and manual Kafka offset commit exist | Processing shows the persisted safe failure reason, stops polling, and distinguishes status reload from starting a new Inspection | Failure stored in Mongo | Callback/worker and focused Inspection tests | DONE | Existing sessions are never silently republished; retry-processing remains deferred |
| Asynchronous processing | Creation persists PENDING before Kafka publication; current worker callbacks are terminal COMPLETED/FAILED, while PROCESSING remains backward-compatible | Session-ID route survives refresh, polls sequentially without overlapping requests, cleans up on unmount, stops on terminal state, exposes elapsed/long-PENDING guidance, and never fabricates PROCESSING or timeout failure | Session states in Mongo | Focused Inspection 80/80 and frontend lint/build | PARTIAL | Reliable publish acknowledgement, create idempotency key, heartbeat, job retry and poison-message handling remain P3-006; an ambiguous create response tells the user to check History before retrying; live stack unavailable during SW-005 verification |
| Inspection/media authorization | Inspection create/read require Store access in addition to tenant URL/session ownership; worker callback keeps its internal organization validation | Authenticated client | Store access derives through active `user_store` for staff | Assignment, ID-tampering, media, and callback tests | DONE | `InspectionServiceImpl`; AI callback contract unchanged |
| Dashboard | `GET /api/dashboard/overview` aggregates persisted Mongo sessions by JWT Organization, accessible Stores, CreatedAt range and timezone; returns truthful status counts, v2-only average, trends and lightweight recent rows | Real KPI cards, Store/date filters, count/compliance charts, recent Inspection/Store links, loading/empty/error/retry states; no production mock dependency | MongoDB `ANALYSIS_SESSION` remains the only source; no SQL reporting table or canonical schema change | Dashboard repository/service/security 12/12; full backend 315 tests with 0 failures/errors and 6 opt-in skips; live API and Hibernate validate; frontend lint/build | DONE | SW-006; browser UI NOT RUN because computer-use could not safely establish current browser URL; compound Mongo index is a production-scale operational recommendation |
| Software baseline readiness | Live authentication, Store/Product/image/embedding, Planogram, Inspection, immutable History, Dashboard, and restart persistence passed on the canonical local stack | Production build passes; exact browser checklist is documented, but automated browser execution was unavailable | MariaDB/Mongo/MinIO records and media survived a full non-destructive infrastructure restart | Backend 315, worker 69, frontend lint/build, Hibernate validation and live API/AI flow pass | PARTIAL | SW-007 is CONDITIONAL READY, not frozen/tagged; see `archive/RETAILVISION_SW007_E2E_REPORT.md` and `archive/RETAILVISION_SOFTWARE_BASELINE.md` |
| Inspection history UI | Real tenant/store-safe list API with lightweight response | Real Store/Planogram/status/date filters, pagination, clear status/score semantics, and History-to-Results navigation | Sessions remain in Mongo only; no SQL history table | Frontend lint/build and live API verification pass; browser UI NOT RUN because no browser instance is available | DONE | `History.tsx`; `inspections.ts`; P3-005 |
| Compliance reports | Single-session snapshot only | Single result view | No aggregate/report persistence | Comparator tests only | PARTIAL | No report endpoints |
| Staff performance | No implementation | No UI | No query/model | None | MISSING | No evidence in source |
| Notifications | No implementation | No UI | No model | None | MISSING | No evidence in source |
| Manual AI correction | Mongo document/repository only | No UI/API/service | `USER_ANNOTATION` collection model | None | PARTIAL | `UserAnnotation`; repository unused |
| Audit logs | Mongo document/repository only | No UI | `SYSTEM_AUDIT_LOG` model | None | PARTIAL | `SystemAuditLog`; repository unused |
| Model version management | Callback records a version string | Results do not expose management | Embedding table can version models but is unused | No lifecycle tests | PARTIAL | `AiResultRequest.aiModelVersion`; worker hardcoded result version |
| Subscription management | Organization plan enum only; the obsolete usage model is no longer a JPA entity | No UI | Plan column exists; no usage table in the canonical schema | None | PARTIAL | No billing/limit enforcement |
| Docker/deployment completeness | Repeatable root PowerShell startup loads local-only configuration and starts backend/worker/frontend | Production build passes; daily start commands documented | Persistent canonical MariaDB and dev MongoDB have health checks; Kafka/MinIO are reused or bootstrapped safely with isolated dev topic/group/bucket | Idempotent initialization, 13-table validation, Hibernate/backend/ADMIN/Kafka/MinIO/worker/frontend smoke pass | DONE | P0-007 plus repository-layout refactor; root [`README.md`](../../README.md); legacy MariaDB and Atlas history remain untouched |

## MVP Planogram Builder verification

- The existing Planogram service and DTOs were retained. The frontend adds the
  missing PUT wrapper, ADMIN edit route, visual shelf/block editor, and persisted
  shelf preview; no SQL or Mongo schema was changed.
- A live canonical API rehearsal created Planogram
  `30a7da56-e588-40f1-9c0e-395394f7cf82` with three shelves and four occurrences
  of the same SKU, reloaded it, then updated it to three blocks across shelves 1
  and 3. Reorder, quantity/position edits, deletion, empty-shelf preservation,
  and unique 1-based row/order values survived the second reload.
- Store and Product ownership remain backend-enforced through Store OrgID and
  organization-scoped Product lookup. The Builder never accepts an OrgID from
  the request body.
- Backend regression passed 257 tests with zero failures/errors; six opt-in
  MariaDB integration tests were skipped. Frontend lint and production build
  passed. Browser UI E2E was NOT RUN because no browser instance was available.
- Inspection creation/read compatibility is unchanged. P3-002 subsequently
  replaced the ProductID-unique quantity comparator with block-aware repeated-SKU
  semantics. MVP-RESULTS-V2 now renders that persisted contract; labeled
  placement accuracy remains pending.

## P3-002 block comparator decision

- `core/compliance.py` remains the single comparator. Detector, DINOv2
  recognition, candidate selection, and canonical SQL were not changed.
- Expected PlanogramProduct records remain distinct and are sorted by 1-based
  ExpectedRow/ExpectedOrder. Missing, duplicate, or non-contiguous placement
  metadata makes placement UNAVAILABLE instead of inventing coordinates.
- Shelf inference clusters bounding boxes by vertical overlap/center affinity and
  maps groups top-to-bottom only when the visible group count agrees with the
  Planogram row count. Missing visible rows or ambiguous overlap are explicit
  limitations; detections are never forced into an expected row.
- Within each inferred shelf, detections are sorted by horizontal center and
  consecutive identical ProductIDs form one observed block. UNKNOWN objects are
  retained without a fabricated SKU; recognized outside-Planogram Products keep
  their ProductID and become EXTRA.
- Same-row ProductID occurrences are paired first. Order inversions are
  MISPLACED, while inserted or missing blocks do not shift every later block into
  a false error. Remaining same-SKU blocks on another row are MISPLACED. Adjacent
  repeated expected SKU blocks become AMBIGUOUS when one continuous observed run
  provides no boundary evidence.
- The primary score is Correct Expected Blocks / Evaluatable Expected Blocks.
  MISSING and MISPLACED remain in the denominator; AMBIGUOUS/UNAVAILABLE are
  excluded only with a persisted reason. Quantity coverage remains a separate
  supplementary KPI.
- Mongo AnalysisSession now preserves comparator version, expected/observed/
  matched snapshots, block counters, limitations, and the v1 quantity fields.
  Backend callbacks accept both historical `quantity-presence-v1` and complete
  `block-compliance-v2` snapshots; historical sessions are not recalculated.
- Synthetic comparator cases and contract regressions pass. A real-model local
  smoke session (`4e2736e7-1081-413f-b566-d41298b8dd64`) also completed and
  persisted the full v2 snapshot: three expected blocks, eight observed blocks,
  zero correct, three missing, and block score `0.0`. The demo image was not a
  labeled ground-truth match for that Planogram, so this verifies pipeline and
  persistence rather than placement accuracy. Labeled placement accuracy remains
  NOT VERIFIED. Results UI rendering of the persisted v2 contract is complete;
  it does not change or reinterpret this accuracy limitation.

## MVP-RESULTS-V2 decision

- `Results.tsx` retains the existing authenticated session lookup, media renderer,
  navigation, and detection overlay. Pending/processing sessions now continue
  polling; failed sessions never enter the completed-result layout.
- Block score/status/counters and quantity coverage are displayed directly from
  `ComplianceResult`. A null block score is shown as unavailable, never `0%`, and
  quantity is not substituted for block compliance.
- Expected blocks are grouped by persisted 1-based ExpectedRow and ExpectedOrder.
  Matched observed quantity/row/order, status, and backend reason are shown on
  each card and in a detail table. Unmatched EXTRA/UNKNOWN/UNAVAILABLE observed
  blocks remain in a separate section.
- Detection boxes retain percentage geometry over an uncropped responsive image.
  Their colors use persisted compliance status, while detector confidence and
  recognition similarity remain separately labeled. Selecting a shelf block
  highlights its associated object IDs without inventing an association.
- Historical `quantity-presence-v1` keeps its quantity/presence table and is not
  labeled Block Compliance. Unknown comparator versions and absent result/image/
  block data render explicit fallback states rather than crashing.
- The real session `4e2736e7-1081-413f-b566-d41298b8dd64` remained available and
  its authenticated API response supplied comparator `2.0.0`, score `0.0`, three
  expected blocks, eight observed blocks, 136 detections, and an image reference.
  Frontend lint/build passed. Browser E2E was NOT RUN because the browser runtime
  reported no available browser instance.

## P3-003 immutable snapshot decision

- Before P3-003, `AnalysisSession` retained identity IDs, media, timestamps and
  terminal AI output, including complete v1/v2 compliance results. It did not
  retain Store/Planogram names, layout, SKU codes, or Product names at creation.
  The worker and read/callback services still depended on the mutable Planogram.
- New inspections persist `inspection-snapshot-v1` before Kafka publication. It
  contains capture time; Store ID/code/name; Planogram ID/code/name/description,
  zone, validity and status; layout; distinct ordered Product blocks with ID,
  SKU, name, quantity, row/order/position; competitor IDs and KPI/target inputs.
  Images remain MinIO references rather than Mongo binary copies.
- The same snapshot is placed on the Kafka event. The worker validates event and
  snapshot identifiers and compares against this frozen input. Legacy queued
  events without a snapshot retain the previous authenticated Planogram fetch;
  missing historical fields stay missing rather than being invented.
- Callback handling validates snapshot identity but does not reload current
  Planogram/Product data. A planogram edit during processing therefore cannot
  change expected blocks. Sequential duplicate callbacks acknowledge terminal
  sessions without overwriting score, failure, media, detections, or snapshots.
- Results prefers snapshot metadata and skips current Product/Store/Planogram
  metadata calls for snapshot-v1 sessions. Legacy v1/v2 sessions retain the
  existing fallback. Read authorization remains tenant-scoped and applies the
  current Store assignment policy without using current Planogram content.
- Mongo `ANALYSIS_SESSION` remains authoritative. No canonical SQL changes or
  duplicate inspection tables were introduced. Existing pre-snapshot sessions
  are not backfilled or recomputed.

## P0-002B2B recognition audit and decision

- Before this slice, the worker downloaded one legacy `referenceImageUrl` per
  Product and generated DINOv2 vectors during every inspection. There was no
  persisted candidate cache or embedding retry lifecycle.
- The worker already loaded the active organization catalog rather than only
  Planogram Products, and the existing inspection callback retained ProductID,
  similarity, bounding boxes, session context, and MongoDB polling behavior.
- The least-invasive integration reuses Kafka with a separate embedding topic,
  stores the normalized vector in canonical `EmbeddingData`, and adds
  worker-only result/candidate endpoints protected by both organization-scoped
  JWT and `X-AI-Worker-Secret`.
- Model name, model version, embedding type, preprocessing version, and vector
  dimension form an explicit shared contract. Mismatched or invalid vectors are
  rejected instead of silently treated as compatible.
- Candidate loading is uncached and queries only ACTIVE Product/image plus READY
  embeddings for the authenticated OrgID. This gives immediate invalidation
  after disable/status changes and prevents cross-organization loading.
- The matcher now accepts multiple references per Product and uses the maximum
  cosine similarity. A low valid similarity remains UNKNOWN; an empty candidate
  pool or invalid dimensions fail the inspection as a system limitation/error.
- YOLO detection, DINOv2 preprocessing/inference, compliance calculation,
  MongoDB result shape, and frontend polling were not rewritten.

## P0-AI-E2E verification

- An isolated canonical stack ran MariaDB 11.4, MongoDB 8, Kafka, MinIO, the
  Spring backend, and the Python worker with real YOLO and DINOv2 models.
- Three uploaded reference images progressed PROCESSING to READY. Persisted
  vectors used the exact `dinov2_vits14/main/IMAGE_FEATURE/
  dinov2-default-224-v1/384` contract; the worker reused them during inspection.
- One real shelf inspection completed with 140 detections: 22 matched the test
  Product and 118 remained UNKNOWN at the configured threshold. MongoDB stored
  ProductIDs, similarities, boxes, compliance, timing, context, and model data.
- Missing MinIO media became FAILED. A job queued while the worker was stopped
  completed after restart, proving Kafka retention/recovery for this scenario.
- Technical pipeline status is PASS. Recognition quality remains PARTIAL without
  labeled fixtures; P3-002 placement logic is unit/contract verified but was not
  rerun here against labeled real multi-row imagery. Results v2 rendering is
  implemented; browser verification remains pending.
- See [`RETAILVISION_DEMO_E2E_REPORT.md`](RETAILVISION_DEMO_E2E_REPORT.md) for
  the latest IDs, counts, test results, and explicit no-production/no-migration
  boundary.

## P0-007 local development verification

- A dedicated MariaDB 11.4.13 container uses host port 33307, database
  `retailvision_dev`, application user `rv_dev`, and the separate persistent
  `retailvision_mariadb_canonical_data` volume. The unchanged canonical SQL is
  imported only into an empty target and the initializer requires 13 tables.
- A dedicated MongoDB 8 development container uses host port 37018 and the
  separate `retailvision_mongodb_dev_data` volume, preventing development
  writes from reaching historical Atlas data.
- Named `retail-vision-kafka` and `retail-vision-minio` containers are reused
  when present or safely created when absent. Development uses isolated Kafka
  topics/consumer group and the private `retailvision-dev-private` bucket;
  scripts never delete containers, topics, objects, or policies.
- The conditional local seeder is restricted to the exact `retailvision_dev`
  JDBC database. It creates one ACTIVE organization, ADMIN, and Store with a
  PasswordEncoder hash, validates existing fixed-ID records, and does not reset
  their data on rerun.
- Initialization was rerun successfully without schema re-import. Hibernate
  validation/backend startup, ADMIN login, Kafka topic connectivity, private
  MinIO upload/read, real worker model startup, frontend HTTP startup, and the
  frontend production build passed. Browser rendering was not required for the deployment acceptance
  criteria and remains NOT RUN for this slice.
- The legacy `retail-vision-mariadb` container and its original volume remain
  present and unchanged. No P0-006 migration or Atlas history mutation ran.
- Exact Windows PowerShell setup, daily start, status/log, non-destructive stop,
  backup, conflict recovery, seed, and E2E commands are documented in
  the root [`README.md`](../../README.md).

## Confirmed schema incompatibilities

- `BaseEntity` no longer forces `OrgID`. Brand and Category now inherit it as
  global reference data, while Product inherits `OrganizationOwnedEntity` and
  maps the canonical `OrgID` ownership column.
- Store maps `OrgID` directly and the legacy `organization_store` runtime
  mapping has been removed. P0-003 now consumes canonical `user_store` through
  one central Store access policy; the prompt's `user_store_assignments` name
  resolves to this canonical table rather than adding a second table.
- User no longer contains refresh-token fields, including transient compatibility
  state. P0-005 maps canonical `user_session`; only SHA-256 hashes of randomly
  generated 256-bit opaque refresh tokens are persisted.
- Product no longer maps or queries `Item_Code`, SubCategory, or
  `ReferenceImageUrl`. Canonical Barcode, Description, ThumbnailURL, and
  ThumbnailObjectKey are mapped. Deprecated DTO fields remain only as API
  compatibility inputs/outputs and never become ORM columns.
- The standalone legacy media migration CLI still reads old
  `ReferenceImageUrl`/`product_reference_image`/competitor data. P0-002B4
  confirmed that it has no Spring component or bean registration, so it is not
  part of runtime ORM or Product CRUD. It remains available only for an
  explicitly invoked legacy migration and was not used to alter the canonical
  schema.
- Runtime Product image management now uses only `product_image`; the old
  migration reader remains isolated and no runtime JPA entity maps
  `product_reference_image`.
- Planogram now maps canonical Store ownership, lifecycle/date/audit fields and
  has no persistent OrgID, BrandID, RowCount, or ColumnCount. Planogram Product
  maps `planogram_product` without a Planogram/Product unique constraint, so one
  SKU can occupy multiple ordered blocks. Legacy `brandId` remains only as an
  ignored request/nullable response compatibility field; Mongo PlanogramConfig
  retains document layout/KPI data and is not a MariaDB column mapping.
- SubCategory, CompetitorProduct, OrganizationCompetitorProduct, and
  OrganizationUsage remain only as deprecated plain compatibility models; they
  are not JPA entities. Their four JpaRepository interfaces and two legacy
  MapStruct persistence mappers were removed. SubCategory/competitor routes
  return 410 instead of querying nonexistent tables.
- Planogram competitor IDs remain unchanged in Mongo PlanogramConfig. The SQL
  service no longer validates or enriches them through relational competitor
  tables; compatibility responses expose the stored ID and leave unavailable
  relational details null.
- The canonical file in this repository defines 13 singular table names, not
  the 16 plural names from the P0-002B4 task preamble. No schema was changed to
  reconcile that external list.

## P0-004 authorization audit decisions

- JWT authentication now rejects inactive users and rejects tokens whose role
  or OrgID no longer matches the canonical user row. SYSTEM_ADMIN is valid only
  with nullable OrgID and receives no implicit tenant context.
- Global Brand/Category reads are available to approved organization roles and
  SYSTEM_ADMIN; all global mutations are restricted to SYSTEM_ADMIN.
- Product, managed thumbnail media, ProductImage, embeddings, Planogram,
  MongoDB AnalysisSession, Inspection, and MinIO access derive ownership from
  authenticated relational context. Parent-child IDs are resolved together.
- P0-003 Store policy remains central: ADMIN is organization-wide, while
  FIELD_AGENT and SALES_MANAGER require an active `user_store` assignment.
- Planogram reads and Inspection creation are no longer covered by the generic
  `authenticated()` fallback. TRIAL_USER remains denied pending an approved
  business policy.
- Worker APIs continue to require both an organization-bound JWT and the
  configured worker secret. Browser embedding APIs do not expose vectors.
- The complete runtime policy and deferred blockers are recorded in
  `docs/RETAILVISION_AUTHORIZATION_MATRIX.md`.

## Verification performed

- SW-007 exercised a new isolated Store, Product with two real READY
  embeddings, a two-row/three-block Planogram, and Inspection
  `0c72a48c-486e-4c66-a363-c27eb4f7ac0a`. The worker persisted COMPLETED with
  comparator 2.0.0; History, immutable metadata, protected media, and Dashboard
  agreed. All four infrastructure containers and the three application
  processes were stopped and restarted without removing volumes, after which
  SQL, Mongo, MinIO, History, and Dashboard data remained available. Backend
  315/315 and worker 69/69 passed; frontend lint/build passed. An existing
  MinIO credential drift was reconciled without deleting its named volume, and
  initialization now detects the mismatch before upload. Browser UI remains
  NOT RUN, so the baseline is CONDITIONAL READY rather than frozen.
- SW-006 removed Dashboard constants and the `analyses` mock dependency from
  production Overview. The API performs a single tenant/Store/date `$match`
  and `$facet` aggregation rather than loading sessions into Java. Counts use
  persisted lifecycle states, while the Block Compliance mean includes only
  valid stored scores from COMPLETED `block-compliance-v2` sessions. Null,
  UNAVAILABLE, and quantity-v1 scores are excluded and empty averages stay null.
- Local Docker infrastructure was started non-destructively. Backend startup
  completed canonical MariaDB Hibernate validation and connected to development
  MongoDB. Live Dashboard API verification read eight existing sessions,
  exercised an authorized Store filter, and rejected a foreign Store with 403.
  Full backend regression passed 315 tests with zero failures/errors and six
  opt-in destructive MariaDB fixture tests skipped; frontend lint/build passed.
  Browser UI is NOT RUN because Windows computer-use could not establish the
  current Chrome URL with sufficient policy confidence. The live collection
  has only `_id_`; a compound tenant/Store/CreatedAt index is deferred to a
  measured, explicit production migration rather than created implicitly.
- SW-005 aligned frontend upload validation with the backend's 1 MiB decoder
  contract, made Store selection and effective Planogram filtering explicit,
  moved session creation before navigation, and made Processing session-ID
  based with sequential non-overlapping polling and terminal-state recovery.
  Focused Inspection tests passed 80/80 and frontend lint/build passed. The
  backend regression excluding the live context passed 302 tests with 0
  failures/errors and 6 conditional skips. The complete 303-test run had one
  environment error because Docker Desktop and the canonical MariaDB port were
  unavailable. Browser UI is NOT RUN; see
  `archive/RETAILVISION_SW005_MANUAL_CHECKLIST.md`.
- SW-004 added tenant/Store-safe Planogram filters, ADMIN-only duplicate and
  lifecycle endpoints, activation validation, and ACTIVE/effective-date
  enforcement for new Inspections. Duplicate copies receive new SQL block and
  Mongo config IDs and never query/copy AnalysisSession history. Focused tests
  and the full backend suite passed: 301 tests, 0 failures/errors, 6 conditional
  skips. Frontend lint/build passed. Browser UI is NOT RUN because computer-use
  reported no available browser; see `archive/RETAILVISION_SW004_MANUAL_CHECKLIST.md`.
- SW-003 introduced one JSON error contract for MVC, domain, validation, and
  security-filter failures. Focused error/security/service tests passed; the
  full backend suite passed 288 tests with 0 failures/errors and 6 conditional
  skips. Frontend lint and production build passed. Browser UI verification is
  NOT RUN because no browser runtime was available; the exact manual checks are
  in [`archive/RETAILVISION_SW003_MANUAL_CHECKLIST.md`](RETAILVISION_SW003_MANUAL_CHECKLIST.md).
- MVP-DEMO-E2E exercised the persistent canonical stack without resetting any
  database or volume. Seeded ADMIN login created SKU
  `DEMO-E2E-20261011-01`, uploaded two protected reference images, selected a
  thumbnail, and reached two persisted READY DINOv2 embeddings.
- The live Planogram `95c1aaa1-c615-4fae-a01b-b3682e1e404c` persisted two
  1-based rows and three ordered blocks, including a repeated SKU. API reload
  and direct MariaDB reads agreed, and a subsequent quantity edit persisted.
- Inspection `886db744-7cae-4813-abbe-d1027100d9b2` completed through the real
  Kafka/YOLO/DINOv2/callback path. MongoDB stored snapshot-v1, 118 detections,
  `block-compliance-v2` / comparator `2.0.0`, and the History/detail APIs
  agreed. The fixture yielded 118 UNKNOWN detections and score 0.0; this is a
  technical pipeline pass, not a placement-accuracy claim.
- Temporarily renaming the current Planogram left the completed session's
  detail and History metadata unchanged, then the current name was restored.
  Store/Planogram/status filters, size-1 pagination, and descending order were
  verified against live MongoDB data.
- Backend regression passed 272 tests with 0 failures/errors and 6 conditional
  skips; worker regression passed 69/69; frontend lint/build passed. Browser UI
  remains NOT RUN because no browser instance was available. Full evidence and
  the manual visual checklist are in `RETAILVISION_DEMO_E2E_REPORT.md`.
- Backend startup logging was hardened so Hibernate connection-pool metadata
  that may contain database credentials is no longer emitted at INFO.

- P0-006A cloned the stopped local MariaDB/MinIO volumes with read-only source
  mounts and backup/restored the configured MongoDB into disposable services.
  The source systems remained untouched.
- The relational rehearsal preserved 6 Organizations, 12 Users, 11 resolved
  Stores, 31 Products, 14 verified ProductImages, 7 Planograms, and 25 blocks.
  `store-004` was quarantined; no Store owner, user assignment, Barcode, raw
  session, SQL parent, or media ObjectKey was guessed.
- The second relational run inserted zero rows and produced identical counts and
  checksums. Hibernate validation passed on the migrated target. Media copy
  verified 78 references/58 unique objects, then copied/updated zero on rerun;
  missing/ambiguous historical references remain explicit exceptions.
- All 48 AnalysisSessions and 12 PlanogramConfigs were preserved in the Mongo
  copy. Historical SQL references were classified resolved/orphan/unresolved;
  no fake relational parents were created. Cutover remains NO-GO pending the
  decisions in
  [`migration/RETAILVISION_P0_006A_DRY_RUN_REPORT.md`](../migration/RETAILVISION_P0_006A_DRY_RUN_REPORT.md).
- P0-006B refined the earlier raw "402 missing Product references" count: 398
  are the literal UNKNOWN sentinel and seven have no ProductID. Only four
  AnalysisSession occurrences across two real-looking IDs lack SQL parents;
  three occurrences resolve to a current Product. PlanogramConfig still has 35
  missing allowed-product occurrences across 11 IDs and 12 missing PlanogramIDs.
- The fresh P0-006B rehearsal again inserted zero rows on its second relational
  run and retained identical checksums. Ten missing media keys also had no
  case-insensitive or same-basename candidate. P0-007 removed the worker `.env`
  from the Git index and ignores future local copies, but security remains NO-GO
  because historical credentials have not been confirmed rotated. See the
  55-row exception manifest and final report.
- The P0-006 canonical regression run imported the unchanged schema into
  MariaDB 11.4; Hibernate validation and all 260 backend tests passed.
- P0-DB-VERIFY imported the unchanged canonical SQL into an isolated MariaDB
  11.4.13 container. All 13 tables were present; the 12 runtime entities passed
  Hibernate `ddl-auto=validate`, while `organization_registration` remains an
  intentional schema-only table.
- Real repository tests persisted Organization/User/Store/UserStore,
  Brand/Category/Product, ProductImage/Embedding, Planogram/blocks, and
  UserSession graphs. Canonical foreign keys, composite/unique keys, and
  organization-scoped queries were exercised against MariaDB.
- Real login, token hash-at-rest, rotation/replay rejection, per-device logout,
  disabled-user, suspended-organization, and nullable-OrgID SYSTEM_ADMIN flows
  passed. Concurrent refresh was repeated ten times; exactly one request won
  each rotation and the remaining request failed closed.
- Backend full regression with the integration profile: 260/260 tests passed,
  including `contextLoads`, schema validation, and 15 MariaDB integration test
  invocations.
- P0-005 frontend TypeScript/Vite production build passed after allowing the
  canonical nullable SYSTEM_ADMIN OrgID in login/refresh/current-user contracts.
- Focused authentication plus MariaDB integration suite: 27/27 tests passed.
  Maven compile and test-compile passed as part of the full run.
- P0-AI-E2E worker suite passed 65/65. Real YOLO detection, DINOv2 inference,
  Kafka jobs, protected MinIO reads, persisted MariaDB embeddings, MongoDB
  results, candidate invalidation, and outage recovery passed. P0-002B2B is DONE.
- Frontend production build passed. Browser/manual rendering is NOT RUN because
  the in-app browser provider exposed no browser in this session; this prevents
  a combined full-E2E PASS even though the backend result API returned real data.
- P0-007 created and smoke-tested the persistent canonical local environment:
  both task-owned databases were healthy, the canonical table count was 13,
  Hibernate/backend and seeded ADMIN login passed, existing Kafka/MinIO were
  reachable, the worker loaded the real models, and frontend startup/build passed.
  Re-running initialization did not re-import the schema or overwrite seed data.
- No production database, canonical schema, or legacy data was changed. The
  disposable verification database was populated only with test fixtures, then
  its dedicated container and volume were removed after verification.
