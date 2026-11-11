> Historical record. Feature status and PASS counts describe the source at the
> recorded date. See [the current review](../FINAL_REVIEW.md) for this working tree.

# RetailVision Implementation Plan

> Historical roadmap/audit dated 2026-10-12. Feature status and verification counts
> below are preserved as evidence of that stage. Current source cleanup and
> checks are tracked in [REFACTORING_PLAN.md](../REFACTORING_PLAN.md).

Updated: 2026-10-12

P0-001, P0-002A, P0-002B1, P0-002B2A, P0-002B3A, P0-002B4, P0-003, P0-004,
P0-005, P0-DB-VERIFY, P0-002B2B, and P0-007 are complete. P0-AI-E2E closed the real
MariaDB/Kafka/MinIO/YOLO/DINOv2 technical gate. The overall E2E task remains
PARTIAL because recognition and placement quality have no labeled benchmark,
and browser rendering could not be run in this session. Results UI now renders
the persisted v2 block snapshot without recalculating compliance. P3-005 adds
the real tenant/store-scoped MongoDB History API and replaces the demo History
screen with filterable, paginated inspection snapshots.
Existing working AI/media/security behavior must remain covered.

Business Demo MVP focus is now Product registration, Planogram authoring, and
Inspection execution. Organization Registration, Staff/Role management UI,
legacy cutover, Dashboard, and Reports are intentionally deferred. The seeded
development ADMIN remains the demo identity; existing authorization is not
bypassed.

MVP-DEMO-E2E verified the real canonical flow from login through Product,
embeddings, Planogram, Inspection, Results API, and History. The technical
API/data/AI path passed. Overall status remains PARTIAL because no browser
instance was available and the selected shelf fixture had no labeled placement
ground truth.

Software Stabilization now includes an ADMIN Store Management flow over the
canonical Store API. Store deletion remains intentionally absent: status is
managed non-destructively through `IsActive`, preserving Planogram and
Inspection references.

SW-002 completes Product Management on the existing registration route. ADMIN
can edit canonical Product fields, deactivate/reactivate Products, manage
reference images and thumbnails, and observe/retry the persisted embedding
lifecycle. Deactivation is non-destructive: historical snapshots and existing
Planogram blocks remain readable, while recognition candidates and new blocks
exclude inactive Products/images.

SW-003 standardizes REST and security failures as safe JSON, preserves
field-level validation details, and distinguishes authentication, authorization,
not-found, conflict, gone, and unexpected server failures. The SPA now handles
these failures centrally, removes mock registration success, provides explicit
unavailable/404 routes, and aligns operational navigation with backend roles.

SW-004 completes Planogram lifecycle management without changing the canonical
schema. Lists support Store/status/Code-or-Name filtering, ADMIN can duplicate
layout metadata and blocks into a new DRAFT, explicit transitions replace
free-form status edits, and only currently effective ACTIVE Planograms can
start new Inspections.

SW-005 stabilizes Inspection creation and status UX around the lifecycle that
the backend actually persists. Analyze explicitly selects an active Store and
currently effective ACTIVE Planogram, validates against the 1 MiB media
contract, retains a selected image across retryable failures, and creates the
session before navigation. Processing is now session-ID-addressable, polls
sequentially, never invents PROCESSING/FAILED, stops on terminal states, and
offers explicit status reload/new-Inspection recovery paths.

SW-006 replaces the production Dashboard sample constants with a tenant- and
Store-scoped MongoDB aggregation. All counters use persisted session status;
Block Compliance averages use only unrounded, valid scores from COMPLETED
`block-compliance-v2` sessions. The Dashboard now provides real filters,
trends, recent Inspections/Stores, and explicit loading, empty, and error states.

SW-007 verified the persistent canonical Software stack through live APIs and
the real AI Worker, including authentication, Store/Product/image lifecycle,
Planogram authoring/lifecycle, Inspection completion, immutable History,
Dashboard, and full restart persistence. Regression is green, but browser UI
automation was unavailable; the Software baseline is therefore CONDITIONAL
READY and has not been frozen or tagged.

## Software Stabilization

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| SW-001 | DONE | Critical | ADMIN Store Management for canonical organization-owned Stores | store backend, frontend Store Management/navigation, Planogram Store selector compatibility | P0-002A, P0-003, P0-004 | ADMIN lists, creates, views, edits, deactivates/reactivates own Stores; canonical fields only; duplicate code and cross-organization access are rejected; active new Store is returned to Planogram Builder; no destructive delete | focused Store/security/schema tests; full backend 279 tests with 0 failures/errors and 6 conditional skips; frontend lint/build; live canonical API create/edit/status/detail/duplicate/list verification; browser UI NOT RUN because no browser was available |
| SW-002 | DONE | Critical | ADMIN Product Management after SKU registration | product backend, Product Catalog/management UI, image/embedding lifecycle, Planogram compatibility | MVP-PRODUCT-REGISTER, P0-002B1, P0-002B2A/B, P0-004 | ADMIN edits canonical Product fields, receives clear duplicate-SKU validation, deactivates/reactivates without hard delete, manages active reference images and thumbnail, sees actual embedding status/retry, and cannot add inactive Products to new Planogram blocks while existing blocks remain editable | focused Product/image/Planogram tests pass; full backend 283 tests with 0 failures/errors and 6 conditional skips; Hibernate validate via context load; frontend lint/build; `git diff --check`; browser UI NOT RUN because no browser was available |
| SW-003 | DONE | Critical | Standardize API errors and harden SPA navigation without changing authorization policy | backend exception/security responses, frontend API errors, auth/public routes, role-aware navigation | P0-004, P0-005, SW-001, SW-002 | REST/security failures use safe structured responses and correct statuses; unexpected failures do not expose internals; forms retain input on failure; mock signup/dead recovery links cannot report success; invalid routes and role navigation fail clearly | error/security/service focused tests; full backend 288 tests with 0 failures/errors and 6 conditional skips; frontend lint/build; manual browser checklist prepared; browser UI NOT RUN because no browser was available |
| SW-004 | DONE | Critical | Complete Store-scoped Planogram list, duplication, lifecycle and Inspection eligibility | planogram backend/frontend, Inspection creation compatibility, Mongo PlanogramConfig | MVP-PLANOGRAM-BUILDER, P0-003, P3-003, SW-003 | Combined filters remain tenant/Store-safe; duplicate creates new SQL/Mongo IDs and preserves repeated blocks without history; transitions are explicit; activation validates Store/date/layout/positions/active Products; only effective ACTIVE Planograms are selectable and accepted for Inspection | lifecycle/filter/duplicate/security/Inspection tests; full backend 301 tests with 0 failures/errors and 6 conditional skips; frontend lint/build; browser checklist prepared; browser UI NOT RUN |
| SW-005 | DONE | Critical | Stabilize Inspection creation, persisted-status polling and recovery UX | Analyze/Processing/Results frontend, existing media and Inspection APIs, Planogram eligibility regression | SW-004, P3-003, P3-005, SW-003 | Active Store/effective Planogram selection, exact upload constraints, preview, submit lock, create-before-navigation, refreshable session URL, sequential polling, truthful terminal states and explicit recovery work without republishing an existing session | focused Inspection 80/80; backend regression excluding live context 302 tests with 0 failures/errors and 6 conditional skips; frontend lint/build; live context blocked by unavailable Docker/MariaDB; browser checklist prepared and UI NOT RUN |
| SW-006 | DONE | Critical | Replace Dashboard mock values with real tenant-safe Inspection analytics | dashboard backend aggregation/API, Overview frontend, Store authorization | P3-003, P3-005, P0-003, SW-003 | JWT-derived Organization and accessible Store scope; date/Store filters; truthful persisted status counts; raw v2-only Block Compliance averages; trends and lightweight recent data; no mock production metrics | focused Dashboard repository/service/security 12/12; full backend 315 tests with 0 failures/errors and 6 conditional MariaDB skips; live MariaDB/Mongo context/Hibernate validation and Dashboard API pass; frontend lint/build; browser UI NOT RUN because Windows computer-use could not establish the current browser URL safely |
| SW-007 | PARTIAL | Critical | Verify the full Software business flow, restart persistence, regressions, and baseline-freeze readiness | local infrastructure, backend, worker, frontend, operational docs | SW-001 through SW-006, MVP-DEMO-E2E | API/data/AI technical flow and restart persistence pass without mocks or destructive reset; browser and AI-accuracy gates are reported independently; baseline documents define the frozen contract | live isolated Store/Product/2-image embedding/2-row Planogram/COMPLETED Inspection/History/Dashboard PASS; restart persistence PASS; backend 315, worker 69, frontend lint/build PASS; Browser E2E NOT RUN, therefore CONDITIONAL READY |

## Business Demo MVP

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| MVP-PRODUCT-REGISTER | DONE | Critical | Register SKU, upload multiple reference images, select thumbnail, observe real embedding lifecycle, retry FAILED, and return to recognition-aware Catalog | frontend Product Catalog/registration, existing Product/Image/Embedding APIs | P0-002B1, P0-002B2A/B, P0-004, P0-007 | ADMIN completes Create -> Upload -> Embed -> READY -> Catalog without Postman/SQL; tenant comes from JWT; failed upload preserves Product; READY is derived only from persisted READY embeddings | frontend lint/build; focused backend 34/34; live canonical API with 2 images and 2 READY embeddings; UI browser E2E NOT RUN |
| MVP-PLANOGRAM-BUILDER | DONE | Critical | Create and edit Store-owned Planograms as shelf rows containing ordered SKU blocks | frontend Planogram Builder/detail preview, existing canonical Planogram APIs | P0-002B3A, P0-003, P2-001 | ADMIN selects Store, authors multiple shelves, repeats/reorders/moves/edits/deletes SKU blocks, saves 1-based row/order values, reloads the same layout, and sees a shelf preview without Postman/SQL | frontend lint/build; backend 257 tests with 0 failures/errors and 6 conditional skips; live canonical create/update/reload smoke; UI browser E2E NOT RUN |
| MVP-RESULTS-V2 | DONE | Critical | Render authoritative block-compliance-v2 inspection results while preserving quantity-presence-v1 history | frontend Results, inspection API contract | P3-002, MVP-PLANOGRAM-BUILDER | Completed sessions show block score/counters, shelf rows, expected/matched/unmatched observed blocks, status reasons, limitations, quantity separately, and linked status-colored detections; null scores remain unavailable; unsupported versions fail safely | frontend lint/build; real session API contract verified; browser E2E NOT RUN because no browser instance was available |
| MVP-DEMO-E2E | PARTIAL | Critical | Verify Login -> Product/embeddings -> Planogram -> Inspection -> Results -> History against the persistent canonical local stack | MariaDB, MongoDB, Kafka, MinIO, backend, AI worker, frontend | MVP-PRODUCT-REGISTER, MVP-PLANOGRAM-BUILDER, MVP-RESULTS-V2, P3-003, P3-005 | Technical API/data/AI flow passes without mocks or schema reset; browser rendering and labeled placement accuracy are reported independently | real Product with 2 READY embeddings; 2-row/3-block Planogram; COMPLETED snapshot-v1 session using comparator 2.0.0; backend 272 tests; worker 69 tests; frontend lint/build; browser NOT RUN |

## P0 — Database and security

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P0-001 | DONE | Critical | Lock the canonical schema and prevent automatic ORM mutation | `database/schema.sql`, JPA config, database tests | None | Exactly 13 expected tables; ownership/image/session columns are asserted; legacy tables excluded; `ddl-auto=validate` | `SchemaContractTest` |
| P0-002A | DONE | Critical | Align Organization, User, Store, and `user_store`; remove legacy `organization_store` runtime mapping | common entity, organization, store, auth, planogram, inspection | P0-001 | Four core tables map canonical columns; Store uses direct `OrgID`; assignments reject cross-organization resources; code and focused tests pass | `CoreEntityMappingTest`, `StoreServiceOwnershipTest`, `UserStoreServiceTest`, existing security regression tests |
| P0-002B1 | DONE | Critical | Align global Brand/Category and organization-scoped Product with the canonical schema | brand, category, product, frontend product contract | P0-002A | Canonical columns and relationships mapped; SKU uniqueness and all Product reads/writes are organization-scoped; legacy Product columns are not queried | `CatalogEntityMappingTest`, `GlobalCatalogServiceTest`, `ProductServiceReferenceTest`, Product/Planogram compatibility tests |
| P0-002B2A | DONE | Critical | Align `product_image` and `product_image_embedding`; add organization-safe multi-image CRUD and thumbnail management | product images/embeddings, media, frontend API contract | P0-002B1 | Canonical image/embedding mappings; multiple images and metadata persist; disable is non-destructive; thumbnail is independently selectable; ownership derives through Product | `ProductImageEntityMappingTest`, `ProductImageServiceTest`, media/Product regression tests |
| P0-002B2B | DONE | Critical | Connect persisted image embeddings to the AI candidate pipeline | product embedding API, AI worker | P0-002B2A | Upload creates PROCESSING job; real worker persists validated READY/FAILED result; retry reuses the row; candidates are exact-contract ACTIVE organization data; matcher supports MAX over multiple references | lifecycle/security tests plus real MariaDB/Kafka/MinIO/DINOv2 embedding and inspection run |
| P0-002B3A | DONE | Critical | Align Planogram and `planogram_product` blocks with store-derived organization ownership | planogram, inspection compatibility, frontend planogram contract | P0-002B1, P0-002A | Canonical columns mapped; ownership derives through Store; repeated SKU blocks and 1-based row/order are representable; cross-organization Product assignment is rejected | mapping/schema/service/authorization/inspection regression tests |
| P0-002B4 | DONE | Critical | Isolate remaining non-canonical relational mappings | SubCategory, competitor, organization usage, Planogram compatibility | P0-002B3A | At completion, runtime JPA inventory contained only 11 entities mapped to canonical tables; P0-005 subsequently added canonical `user_session`; four obsolete repositories are removed; legacy routes fail explicitly with 410; competitor IDs remain Mongo PlanogramConfig metadata | `LegacyRelationalIsolationTest`, schema/Product/Planogram/Store/Inspection regressions; live MariaDB validation passed in P0-DB-VERIFY |
| P0-003 | DONE | Critical | Complete staff Store authorization using `user_store` | store/auth/planogram/inspection | P0-002A | ADMIN sees its organization Stores without assignments; FIELD_AGENT/SALES_MANAGER see and operate only on active assigned Stores; Planogram and Inspection derive the same policy through Store; cross-organization access remains denied | `StoreAccessServiceTest`, assignment integrity, Planogram/Inspection service and HTTP regressions |
| P0-004 | DONE | Critical | Complete tenant/IDOR authorization matrix around authenticated user and relational ownership | security/services/repositories | P0-002B4, P0-003 | JWT role/OrgID is bound to the active user; tenant resources and parent-child IDs are scoped; Store assignments are retained; global Brand/Category writes require SYSTEM_ADMIN; worker routes require tenant JWT plus secret | authorization matrix plus JWT/global catalog/Product/media/Planogram/Inspection/worker/Store regression tests |
| P0-005 | DONE | High | Replace user-row refresh token with hashed `user_session` records | auth, minimal frontend identity contract | P0-002A | Canonical session mapping, SHA-256 hash-at-rest for high-entropy tokens, rotation under pessimistic locking, per-session logout/revocation, multiple devices, active user/organization and role/OrgID validation; concurrent lock losers fail closed | Unit lifecycle tests plus live MariaDB login/refresh/logout, ten concurrent rotation repetitions, Hibernate validation, and full backend regression pass |
| P0-DB-VERIFY | DONE | Critical | Verify canonical MariaDB schema, runtime ORM, repositories, and authentication lifecycle | database, JPA, auth | P0-001 through P0-005 | Unchanged canonical SQL imports into an isolated MariaDB 11.4 database; all 12 runtime entities validate; canonical relationship graph, keys, tenant isolation, and session lifecycle work against the real engine | `MariaDbCanonicalIntegrationTest`, `PlanogrambackendApplicationTests`, full backend suite 260/260 |
| P0-AI-E2E | PARTIAL | Critical | Verify the real canonical AI pipeline without migration/cutover | MariaDB, MongoDB, Kafka, MinIO, backend, worker, frontend | P0-002B2B, P0-DB-VERIFY | Technical pipeline PASS; quality, placement compliance, and browser verification reported independently | real models/infrastructure/API; backend 254 tests after task changes; worker 65 tests; frontend build |
| P0-006 | PARTIAL | High | Produce a reviewed non-destructive migration from the legacy dump | database migrations | P0-002B4, owner data decisions | P0-006A/B prepared scripts and disposable rehearsal; unresolved ownership/media/security exceptions keep cutover NO-GO | disposable MariaDB migration rehearsal and exception manifest |
| P0-007 | DONE | High | Complete persistent, secret-safe local development environment | Compose/env/scripts/docs/local seed | P0-002B4 | Canonical MariaDB and dev MongoDB persist with health checks; Kafka/MinIO are reused or created safely on a fresh machine; guarded ADMIN seed and repeatable root startup/stop/backup procedures work without touching legacy MariaDB or Atlas | idempotent initialization; 13-table check; Hibernate/backend/ADMIN/Kafka/MinIO/worker/frontend smoke; seeder tests |

## P1 — Authentication and organization

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P1-001 | TODO | High | Organization registration and approval with first ADMIN creation | organization/auth/frontend | P0-002, P0-005 | Atomic approval creates organization + first admin; rejected request records reason; no privilege self-selection | integration/security tests |
| P1-002 | TODO | High | Organization profile read/update | organization/frontend | P0-004 | ADMIN can update own profile only; read roles defined | IDOR + validation tests |
| P1-003 | TODO | High | Staff management UI and hardened APIs | auth/frontend | P0-004 | Create/list/update/disable staff; SYSTEM_ADMIN cannot be created by org ADMIN; secrets omitted | controller/service/UI tests |
| P1-004 | TODO | High | Change-password and revoke sessions | auth/frontend | P0-005 | Verify current password; re-hash new password; revoke other sessions; audit event | auth tests |
| P1-005 | PARTIAL | High | Store CRUD and staff multi-store assignment UI/API | store/frontend | P0-003 | SW-001 completes ADMIN Store create/list/detail/edit and safe active-state management; staff assignment API/UI remains | Store ownership/security/API regression and frontend lint/build pass; staff assignment UI tests pending |

## P2 — Product catalog and planogram

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P2-001 | DONE | High | Complete Product CRUD status/search/filter UX on top of the aligned canonical Product model | product/frontend | P0-002B1, P0-004 | Create/list/client-side search/status filter, canonical edit, and non-destructive deactivate/reactivate are available through one Product flow; duplicate SKU and tenant isolation remain enforced | SW-002 Product service/Planogram compatibility tests, full backend regression, frontend lint/build; browser E2E NOT RUN |
| P2-002 | DONE | High | Complete Product image management UI on top of the canonical upload/metadata/thumbnail backend | product/media/frontend | P2-001, P0-002B2A | Upload/list/preview/thumbnail, per-image embedding status/retry, and confirmed non-destructive image disable are available; inactive images cannot become thumbnails or recognition candidates | SW-002 image lifecycle regression and frontend lint/build; browser E2E NOT RUN |
| P2-003 | PARTIAL | High | Operationalize embedding jobs and `product_image_embedding` status/version lifecycle | product/AI worker | P0-002B2B | Registration UI polls PROCESSING/READY/FAILED and exposes FAILED retry; deployment-wide reprocessing/operations remain | contract, focused backend, and live two-image READY integration tests |
| P2-004 | TODO | Medium | Implement global Brand/Category administration policy | brand/category/frontend | P0-004 | Access policy is explicit; product references validated; no fake tenant column | security/service tests |
| P2-005 | DONE | High | Complete Planogram CRUD UX on the aligned store-owned model | planogram/frontend | P0-003, P2-001 | Visual create/edit/reload/preview plus tenant-safe Store/status/search list filters are complete; lifecycle uses non-destructive status rather than hard delete | SW-004 filter/ownership regression, frontend lint/build, and prior live canonical Builder smoke; browser E2E NOT RUN |
| P2-006 | DONE | Medium | Add lifecycle transitions, preview, and duplicate planogram | planogram/frontend | P2-005 | Explicit transition policy and activation validation are enforced; duplicate receives new Planogram/block/config IDs, preserves layout/repeated SKU, starts DRAFT, and never copies Inspection history | SW-004 lifecycle/duplicate/Inspection tests and frontend lint/build; browser E2E NOT RUN |

## P3 — AI inspection

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P3-001 | DONE | High | Adapt worker candidate loading to persisted multi-image embeddings while retaining recognizer interface | AI worker/product API | P2-003 | Persisted organization-wide multi-reference loading is verified without changing the recognizer abstraction | interface/contract tests plus real DINOv2 multi-reference candidate and inspection run |
| P3-002 | DONE | High | Implement deterministic block-level CORRECT/MISPLACED/MISSING/EXTRA/UNKNOWN/AMBIGUOUS comparison | AI worker comparator, Mongo inspection contract, frontend API/Results UI | P2-005 | Expected blocks remain distinct; visible rows and consecutive SKU runs form observed blocks; repeated SKU, row/order errors and uncertainty are explicit; primary score uses evaluatable expected blocks; quantity remains supplementary; historical v1 snapshots remain readable and visually distinct | 20 focused comparator scenarios; worker 66/66; backend 260 tests (0 failures/errors, 6 conditional skips); frontend lint/build; real-model v2 callback/persistence/API smoke |
| P3-003 | DONE | High | Persist immutable inspection history and planogram snapshot | inspection Mongo contract, Kafka event, AI worker, Results metadata | P2-005 | Snapshot-v1 captures Store/Planogram/Product block metadata and comparator inputs before queueing; worker consumes that frozen input; terminal callbacks cannot overwrite results; Results prefers snapshot data; legacy sessions remain readable without fabricated metadata | focused backend 71/71; full backend 264 tests with 0 failures/errors and 6 conditional skips; worker 69/69; frontend lint/build |
| P3-004 | TODO | Medium | Add annotated image generation/upload | worker/media/frontend | P3-002 | Worker produces protected annotated asset; original retained; UI fallback remains | image/security tests |
| P3-005 | DONE | High | Add inspection list/filter API and replace demo History | inspection/frontend | P3-003 | Tenant/store/user authorization; stable pagination; Store/Planogram/status/date filters; immutable metadata; History-to-Results navigation | focused query/service/security tests; backend 272 tests with 0 failures/errors and 6 conditional skips; frontend lint/build; live local Mongo/API snapshot verification; browser UI NOT RUN |
| P3-006 | TODO | Medium | Harden asynchronous job lifecycle | worker/backend/Kafka | P3-003 | PROCESSING heartbeat/state, retry/idempotency, poison-message handling, observable failure | worker/integration tests |

### Minimal inspection persistence decision

MongoDB `ANALYSIS_SESSION` remains the single authoritative inspection store.
P3-003 embeds versioned `inspection-snapshot-v1` business input beside the
existing media/result snapshot, so adding duplicate `shelf_check`/`check_result`
tables is not justified. Reporting/list requirements should add Mongo indexes
and projections in P3-005. A future move to MariaDB would require an explicit
migration rather than dual writes.

## P4 — Dashboard and reports

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P4-001 | DONE | Medium | Real dashboard summaries | inspection/reporting/frontend | P3-003 | Date/store-scoped MongoDB metrics replace sample constants; status and v2 score semantics remain historical and tenant-safe | SW-006 aggregation/service/security tests, live API verification, frontend lint/build; browser UI NOT RUN |
| P4-002 | TODO | Medium | Compliance/store reports and filters | reporting/frontend | P3-005 | Paginated aggregates reconcile with inspection detail | aggregation tests |
| P4-003 | TODO | Low | Staff performance reporting | reporting/frontend | P3-005 | Metrics and access policy documented; no cross-org leakage | authorization/query tests |

## P5 — Optional enhancements

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P5-001 | TODO | Low | Manual correction workflow | annotation/frontend | P3-003 | Submit/review correction with tenant ownership and audit trail | workflow/security tests |
| P5-002 | TODO | Low | Notifications | new module/frontend | P3-005 | Explicit channels/events/preferences | unit/integration tests |
| P5-003 | TODO | Medium | Wire immutable audit logs to sensitive mutations | audit/all services | P1/P2 stable | Actor, action, target, before/after, time; tenant-safe reads | audit tests |
| P5-004 | TODO | Low | Subscription enforcement and usage | organization/frontend | P4-001 | Plan limits defined and enforced without legacy table assumptions | policy tests |
| P5-005 | TODO | Low | Model management | product/worker/admin UI | P2-003 | Activate/version/rollback model metadata without hardcoding business services | lifecycle tests |

## Next task acceptance criteria

**Next recommended task:** complete the SW-007 manual browser checklist and
approve the candidate baseline before creating any freeze tag. After that,
P3-006 should harden the asynchronous PROCESSING,
heartbeat, retry, idempotency, and poison-message lifecycle. P3-004 annotated
image generation remains an independent medium-priority task; the established
IDs have not been renamed. A labeled placement dataset is still required before
claiming placement accuracy. Legacy cutover remains NO-GO until the P0-006
exception and credential-rotation decisions close.

### SW-006 Dashboard contract and verification

- `GET /api/dashboard/overview` accepts optional `createdFrom`, `createdTo`,
  `storeId`, and `timeZone`. It does not accept an Organization ID. Missing
  dates default to the most recent 30 days; ranges over 366 days are rejected.
- Every metric uses `CreatedAt` for inclusion. Daily buckets also use
  `CreatedAt`, grouped in the validated IANA timezone supplied by the client.
  This keeps status counters and both trends on one auditable population.
- Total and PENDING/PROCESSING/COMPLETED/FAILED counters read persisted status
  directly. A long-running PENDING session is not reclassified.
- Average Block Compliance is the arithmetic mean of stored, unrounded
  `complianceResult.blockComplianceScore` values where Status is COMPLETED,
  model version is `block-compliance-v2`, status is not UNAVAILABLE, and the
  numeric score is between 0 and 100. Null/UNAVAILABLE and quantity-v1 sessions
  are excluded; the eligible-session count is returned beside the average.
  With no eligible session the average is `null`, never a fabricated `0%`.
- One `$match` followed by one `$facet` produces summary, daily trends,
  eight recent Inspections, and five recent Stores. Recent projection excludes
  media, detections, bounding boxes, and expected/observed/matched block data.
  Snapshot labels are used when present; legacy missing labels remain missing.
- Both the count population and recent/trend facets require JWT-derived
  `Context.OrgID` and accessible Store IDs. ADMIN sees its Organization;
  FIELD_AGENT and SALES_MANAGER remain assignment-scoped. An inaccessible
  explicit Store filter is rejected before MongoDB aggregation.
- Local infrastructure was started without deleting volumes. The live API read
  eight existing sessions (five COMPLETED and three FAILED), returned one daily
  trend/store group, and accepted the authorized Store filter; a foreign Store
  filter returned 403. No session or historical document was modified.
- The live collection currently has only MongoDB's `_id_` index. At current
  demo volume no automatic index mutation is justified. Before production
  scale, provision and measure a compound index beginning with
  `Context.OrgID`, `Context.StoreID`, and `CreatedAt` through an explicit,
  reviewed operational migration.
- Full backend regression passed 315 tests with zero failures/errors and six
  opt-in MariaDB fixture tests skipped. The application context connected to
  canonical MariaDB and MongoDB and completed Hibernate `validate`. Frontend
  lint and production build passed. Browser UI verification is NOT RUN because
  Windows computer-use stopped when it could not determine the current Chrome
  URL with sufficient confidence; no unsafe browser input was attempted.

### P3-005 verification

- `GET /api/inspections` accepts zero-based `page`, bounded `size` (1-100),
  optional `storeId`, `planogramId`, `status`, `createdFrom`, and `createdTo`.
  Results are ordered by `CreatedAt DESC, SessionID DESC` for a stable tie-break.
- Both count and content queries require JWT-derived `Context.OrgID` and the
  current user's accessible Store IDs. A requested inaccessible Store is denied
  before MongoDB is queried; the frontend never supplies an Organization ID.
- List projection returns only identifiers, timestamps, frozen Store/Planogram/
  Zone labels, lifecycle state, version fields, v2 block score, quantity KPI,
  and FAILED reason. It excludes media, detections, bounding boxes, expected/
  observed/matched blocks, and other full result data.
- Snapshot-v1 labels come only from `InspectionSnapshot`. Legacy rows retain
  context IDs and missing labels remain missing. Quantity-presence-v1 is never
  presented as Block Compliance; null/UNAVAILABLE v2 scores remain null.
- The History screen uses the real endpoint, persists filters/page in the URL,
  handles loading/empty/error states, and links each row to the existing Results
  route without recalculating historical output.
- Backend startup against local MariaDB 11.4 completed Hibernate validation;
  the full suite reported 272 tests, 0 failures, 0 errors, and 6 conditional
  MariaDB integration skips. Frontend lint and production build passed.
- Local disposable verification created session
  `3e793195-579f-44cd-8361-af13c4095623`, confirmed snapshot-v1 directly in
  MongoDB, then temporarily renamed and restored its demo Planogram. Detail and
  list retained the original frozen name and agreed on session metadata. The
  local worker/model was not started, so live AI completion is NOT RUN and the
  verification session remains PENDING. Browser UI verification is NOT RUN
  because the browser runtime reported no available browser instance.

P3-002 real-model smoke session
`4e2736e7-1081-413f-b566-d41298b8dd64` completed through the local
MariaDB/Kafka/MinIO/YOLO/DINOv2/backend/worker path and persisted comparator
version `2.0.0`, three expected-block snapshots, eight observed-block snapshots,
and a complete match result. Its block score was `0.0` (zero correct and three
missing expected blocks) for the unmatched demo image/planogram pair. This
verifies execution and persistence only; it is not a placement-accuracy claim.
