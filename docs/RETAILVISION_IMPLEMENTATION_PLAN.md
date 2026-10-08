# RetailVision Implementation Plan

Updated: 2026-10-08

P0-001 and the P0-002A core organization/user/store slice are complete. The next
task is P0-002B. Tasks must be completed in dependency order and existing working
AI/media/security behavior must remain covered.

## P0 — Database and security

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P0-001 | DONE | Critical | Lock the canonical schema and prevent automatic ORM mutation | `database/schema.sql`, JPA config, database tests | None | Exactly 13 expected tables; ownership/image/session columns are asserted; legacy tables excluded; `ddl-auto=validate` | `SchemaContractTest` |
| P0-002A | DONE | Critical | Align Organization, User, Store, and `user_store`; remove legacy `organization_store` runtime mapping | common entity, organization, store, auth, planogram, inspection | P0-001 | Four core tables map canonical columns; Store uses direct `OrgID`; assignments reject cross-organization resources; code and focused tests pass | `CoreEntityMappingTest`, `StoreServiceOwnershipTest`, `UserStoreServiceTest`, existing security regression tests |
| P0-002B | TODO | Critical | Align remaining relational entities and repositories with the canonical schema | brand, category, product, product images/embeddings, planogram | P0-002A | No entity/query references removed tables or nonexistent columns; clean-schema Hibernate validation passes | MariaDB schema integration test plus repository tests |
| P0-003 | TODO | Critical | Complete staff Store authorization using `user_store` | store/auth/planogram/inspection | P0-002A | ADMIN sees its org stores; staff sees only assigned active stores; cross-store ID changes return 404/403 consistently | service + HTTP authorization matrix |
| P0-004 | TODO | Critical | Rebuild tenant checks around authenticated user and relational ownership, including global Brand/Category | security/services/repositories | P0-002B, P0-003 | Organization A cannot read/mutate B resources; client headers/query parameters cannot select tenant | IDOR tests for every resource |
| P0-005 | TODO | High | Replace user-row refresh token with hashed `user_session` records | auth | P0-002A | Rotation, logout, expiry, revocation, multiple devices; raw refresh token never persisted/returned | lifecycle and repository tests |
| P0-006 | TODO | High | Produce a reviewed non-destructive migration from the legacy dump | database migrations | P0-002B, owner data decisions | Dry run reports conflicts; no drop/reset; deduplication and ownership decisions documented | disposable MariaDB migration test |
| P0-007 | TODO | High | Complete local deployment definition without embedding secrets | Compose/env/docs | P0-002B | MariaDB, MongoDB, Kafka, MinIO, backend prerequisites documented/health-checked | compose config and startup smoke test |

## P1 — Authentication and organization

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P1-001 | TODO | High | Organization registration and approval with first ADMIN creation | organization/auth/frontend | P0-002, P0-005 | Atomic approval creates organization + first admin; rejected request records reason; no privilege self-selection | integration/security tests |
| P1-002 | TODO | High | Organization profile read/update | organization/frontend | P0-004 | ADMIN can update own profile only; read roles defined | IDOR + validation tests |
| P1-003 | TODO | High | Staff management UI and hardened APIs | auth/frontend | P0-004 | Create/list/update/disable staff; SYSTEM_ADMIN cannot be created by org ADMIN; secrets omitted | controller/service/UI tests |
| P1-004 | TODO | High | Change-password and revoke sessions | auth/frontend | P0-005 | Verify current password; re-hash new password; revoke other sessions; audit event | auth tests |
| P1-005 | TODO | High | Store CRUD and staff multi-store assignment UI/API | store/frontend | P0-003 | Organization ADMIN manages own stores/assignments; deactivate safely | authorization + UI tests |

## P2 — Product catalog and planogram

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P2-001 | TODO | High | Align Product CRUD DTO/entity/API with new columns and status behavior | product/frontend | P0-002, P0-004 | Org-scoped SKU uniqueness; create/update/disable/list/search/filter | repository/service/API tests |
| P2-002 | TODO | High | Implement `product_image` upload/metadata/thumbnail lifecycle | product/media/frontend | P2-001 | Multiple images, explicit thumbnail, ownership checks, no orphaned metadata | service/media/security tests |
| P2-003 | TODO | High | Implement embedding jobs and `product_image_embedding` status/version lifecycle | product/AI worker | P2-002 | PROCESSING→READY/FAILED, model/version uniqueness, reusable vectors | contract + worker tests |
| P2-004 | TODO | Medium | Implement global Brand/Category administration policy | brand/category/frontend | P0-004 | Access policy is explicit; product references validated; no fake tenant column | security/service tests |
| P2-005 | TODO | High | Align Planogram CRUD/items with store-derived organization ownership | planogram/frontend | P0-003, P2-001 | Create/update/list-by-store; fields match schema; items can represent repeated SKU positions | service/API tests |
| P2-006 | TODO | Medium | Add lifecycle transitions, preview, and duplicate planogram | planogram/frontend | P2-005 | Valid DRAFT/ACTIVE transitions; activation validation; copied code/ID unique | transition/UI tests |

## P3 — AI inspection

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P3-001 | TODO | High | Adapt worker candidate loading to persisted multi-image embeddings while retaining recognizer interface | AI worker/product API | P2-003 | All active org SKUs are candidates; new SKU requires no model retraining; DINO can later be replaced by GCD | interface/contract/integration tests |
| P3-002 | TODO | High | Define comparator semantics for CORRECT/MISPLACED/MISSING/EXTRA/UNKNOWN | comparator/planogram | P2-005 | Each status has deterministic documented rules; unavailable dimensions are explicit | table-driven comparator tests |
| P3-003 | TODO | High | Persist immutable inspection history and planogram snapshot | inspection/database | P2-005 | Context, actor, images, status, timestamp, detections, issues, model/version, snapshot are immutable/history-safe | persistence/integration tests |
| P3-004 | TODO | Medium | Add annotated image generation/upload | worker/media/frontend | P3-002 | Worker produces protected annotated asset; original retained; UI fallback remains | image/security tests |
| P3-005 | TODO | High | Add inspection list/filter API and replace demo History | inspection/frontend | P3-003 | Tenant/store/user authorization; pagination; date/status/store filters | API/UI tests |
| P3-006 | TODO | Medium | Harden asynchronous job lifecycle | worker/backend/Kafka | P3-003 | PROCESSING heartbeat/state, retry/idempotency, poison-message handling, observable failure | worker/integration tests |

### Minimal inspection persistence decision

Do not add `shelf_check` and `check_result` immediately: the current application
already persists `ANALYSIS_SESSION` in MongoDB. P3-003 must first decide whether
Mongo remains the authoritative inspection store. If MariaDB is required, add
only:

- `shelf_check`: IDs for organization/store/planogram/user, original and
  annotated ObjectKeys/URLs, processing status/timestamps, model/version, and a
  planogram snapshot JSON/version.
- `check_result`: child rows (or one validated JSON payload if query needs do not
  justify rows) for prediction, confidence, bounding box, and issue status.

The decision must be based on reporting/query requirements and include a safe
migration from existing Mongo sessions; duplicate persistence is not acceptable.

## P4 — Dashboard and reports

| ID | Status | Priority | Description | Affected modules | Dependencies | Acceptance criteria | Tests |
|---|---|---|---|---|---|---|---|
| P4-001 | TODO | Medium | Real dashboard summaries | inspection/reporting/frontend | P3-003 | Date/store-scoped metrics replace sample constants | query + UI tests |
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

**P0-002B — Align remaining relational entities and repositories** is next.
Align Brand and Category as global reference data, then Product,
`product_image`, `product_image_embedding`, Planogram, and Planogram items.
Remove or isolate mappings that have no canonical table (including SubCategory,
legacy competitor mappings, and OrganizationUsage). Finish with repository tests
and Hibernate `validate` against a clean canonical MariaDB. Do not migrate or
drop legacy data in this task.
