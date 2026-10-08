# RetailVision Feature Audit

Audit date: 2026-10-08

## Scope and architecture

The repository contains a React 19/Vite SPA, a Spring Boot 4 backend, and a
Python AI worker. MariaDB stores identity, catalog, store, and planogram data.
MongoDB stores planogram configuration and inspection documents. Kafka carries
inspection requests, and MinIO stores private product/inspection images. The AI
worker uses a YOLO SKU-110K detector, DINOv2 embeddings, and cosine matching.

The canonical MariaDB contract is `be/planogram-backend/database/schema.sql`.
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
| Legacy-to-new data migration | Only legacy product-reference migration exists | N/A | No migration for ownership/catalog/session changes | Legacy media tests only | MISSING | `database/migrations/001_add_product_reference_images.sql` |
| ORM compatibility with new schema | Organization/User/Store/`user_store` aligned; catalog and planogram mappings remain legacy | N/A | Core ownership schema aligned | Core mapping tests pass; no live MariaDB validation | PARTIAL | P0-002A complete; P0-002B pending |
| Register organization | No controller/service | Signup is explicitly mocked | `organization_registration` exists | None | MISSING | `Signup.tsx`; no organization controller |
| Create first organization admin | No bootstrap/approval flow | No real flow | Tables can represent it | None | MISSING | Only `UserService.createUser`, which requires an existing ADMIN |
| Login | Password authentication and JWT issuance exist | Login calls `/api/auth/login` | User columns differ from ORM refresh fields | Legacy lifecycle tests | BROKEN | `AuthServiceImpl.login`; `Login.tsx`; new `user` has no `RefreshToken` |
| Logout | Revokes one legacy refresh token and clears cookie | AuthProvider calls logout | New schema uses `user_session` | Legacy lifecycle tests | BROKEN | `AuthServiceImpl.logout`; `AuthProvider.logout` |
| Refresh/session management | Rotation exists for one plaintext token per user | Axios single-flight refresh exists | `user_session` expects hashed multi-device sessions | Strong legacy tests | BROKEN | `AuthServiceImpl`; `axiosClient.ts`; `user_session` schema |
| Change password | No endpoint/service | No screen | Can update `PasswordHash` | None | MISSING | No matching route or method |
| Organization profile | Repository/entity only | No screen | `organization` supports profile fields | None | MISSING | `OrganizationRepository` has no service/controller |
| Create staff | ADMIN-scoped backend logic exists | No staff UI | `user` supports staff | Unit coverage absent; schema mismatch | PARTIAL | `POST /api/users`; `UserServiceImpl.createUser` |
| Update staff | Backend update exists | No staff UI | Supported by `user` | No focused tests | PARTIAL | `PUT /api/users/{id}` |
| Disable staff | Soft disable and legacy refresh revoke exist | No staff UI | `IsActive` exists | No focused tests | PARTIAL | `PATCH /api/users/{id}/status`; `DELETE /api/users/{id}` |
| List staff | Organization-filtered backend exists | No staff UI | `user.OrgID` exists | No focused tests | PARTIAL | `GET /api/users`; `findAllByOrgId` |
| Role-based authorization | Spring route/method rules exist | ProtectedRoute gates selected pages | Role enum matches five roles | Security tests cover planogram/media/inspection | PARTIAL | `SecurityConfig`; `ProtectedRoute`; incomplete endpoint matrix |
| Create/update/disable store | Create/update now use current organization ownership; dedicated disable/delete remains absent | No management screen | `store.OrgID` mapped directly | Ownership unit tests | PARTIAL | `StoreServiceImpl`; `StoreServiceOwnershipTest` |
| Assign staff to multiple stores | Entity, composite key, repository, and internal assignment service exist; no API yet | No UI | `user_store` mapped | Same/cross-organization service tests | PARTIAL | `UserStoreServiceImpl`; `UserStoreServiceTest` |
| List organization stores | Reads active stores directly by `store.OrgID` | Store selector uses `/api/stores` | No bridge table | Ownership unit tests | PARTIAL | `StoreServiceImpl.getMyStores`; per-user filtering is P0-003 |
| Store-based access control | Planogram/inspection verify direct Store ownership; staff assignment enforcement pending | No assignment awareness | `user_store` is available for authorization | Direct-ownership regression tests | PARTIAL | P0-003 must apply `UserStoreRepository` to staff reads |
| Organization data isolation | JWT-derived tenant plus explicit OrgID queries protect many resources | Token used consistently | New global Brand/Category conflict with `@TenantId` model | Security tests cover several ID-tampering cases | PARTIAL | `JwtAuthFilter`; planogram/inspection/media security tests |
| Create product | Service validates SKU and relationships | No create UI | New product columns differ; old required Item/SubCategory fields remain in ORM | Legacy product tests | BROKEN | `POST /api/products`; `ProductServiceImpl`; `Product` |
| Update product | Backend exists | No edit UI | Same schema mismatch | Legacy product tests | BROKEN | `PUT /api/products/{id}` |
| Disable product | Can update `isActive` only through full update | No UI | `IsActive` exists | Indirect tests only | PARTIAL | No dedicated status endpoint |
| Product list/search/filter | Org-scoped list exists; no backend search/filter | Client-side search/status filter works | Product ORM incompatible | No frontend tests | BROKEN | `GET /api/products`; `Products.tsx` |
| Manage brand/category | CRUD lacks delete/disable endpoints and assumes tenant-owned master data | No management UI | New Brand/Category are global and have no OrgID | No focused tests | BROKEN | `BrandServiceImpl`; `CategoryServiceImpl`; schema |
| Multiple product images | Legacy `product_reference_image` collection supports up to eight URLs | Product UI displays only primary | New table is `product_image` with object metadata/status | Legacy policy/service tests | BROKEN | `ProductReferenceImage`; `001_add_product_reference_images.sql`; new schema |
| Select thumbnail | Legacy primary URL selection exists | No selector UI | New product has ThumbnailURL/ObjectKey | Legacy mapper tests | BROKEN | `ProductReferenceImageResponseMapper`; `Product` mismatch |
| Generate reference embeddings | Worker generates DINOv2 embeddings at inspection time | N/A | `product_image_embedding` unused | Worker bridge tests require unavailable Python deps locally | PARTIAL | `candidate_embeddings.py`; no embedding persistence service |
| Embedding processing status | No API/job lifecycle | No UI | Status column exists | None | MISSING | No entity/repository for `product_image_embedding` |
| Add SKU without full retraining | Dynamic catalog references are embedded at runtime | No create UI | Persistence layer currently incompatible | Worker tests exist but not runnable in current environment | PARTIAL | `worker.py`; `build_candidate_embeddings` |
| Organization-wide recognition pool | Worker fetches all active `/api/products`, then merges planogram products | N/A | Depends on fixed product ORM | Python bridge tests exist | PARTIAL | `backend_client.fetch_products`; `worker.py` |
| Duplicate SKU prevention | Service and DB unique key are organization-scoped | N/A | `uq_product_org_sku` exists | Legacy service tests | PARTIAL | `existsBySkuCodeAndOrgId`; incompatible entity blocks runtime |
| Create planogram | ADMIN service validates legacy organization-store mapping | Create screen is connected | New planogram has no OrgID/BrandID and requires ValidFrom | Mutation tests target legacy model | BROKEN | `POST /api/planograms`; `CreatePlanogram.tsx` |
| Update planogram | Backend endpoint exists | No edit screen/API wrapper | ORM incompatible | Mutation tests | BROKEN | `PUT /api/planograms/{id}` |
| List planograms by store | Only list-all-by-organization exists | Lists all returned records | New ownership derives through Store | No store-filter endpoint tests | MISSING | `GET /api/planograms` has no store filter |
| Add/remove planogram products | Full update deletes/recreates item list | Create screen manages list | New table permits repeated SKU positions; service rejects duplicate product IDs | Tests cover references, not new semantics | PARTIAL | `savePlanogramProducts`; `deleteAllByPlanogramId` |
| ExpectedQuantity | Read/write/validation/comparator support exists | Create/detail/result UI uses it | Column exists and is non-null/default 1 | Java and Python comparator tests | PARTIAL | Service accepts null/zero while schema is non-null |
| ExpectedRow | Read/write and geometric observation exist | Create/detail/result UI | Column exists | Comparator tests | PARTIAL | Placement is explicitly reported unavailable |
| ExpectedOrder | Read/write and geometric observation exist | Create/detail/result UI | Column exists | Comparator tests | PARTIAL | No authoritative order compliance semantics |
| ExpectedPosition | Stored and returned | Create/detail/result UI | Column exists | No evaluator test | PARTIAL | Comparator does not interpret position text |
| Draft/active lifecycle | Status enum validation only; no transition policy or activation endpoint | Status selected at create | Enum exists | Basic validation tests | PARTIAL | Any allowed status can be submitted directly |
| Planogram preview | Detail screen shows layout/products | Detail UI exists | Mongo layout plus SQL items | No frontend tests | PARTIAL | Preview is a data grid, not a validated shelf renderer |
| Duplicate planogram | No endpoint/service | No UI | Possible with new IDs/code | None | MISSING | No matching route |
| Validate product organization | Explicit OrgID product lookup exists | N/A | Product is organization-owned | Mutation tests | PARTIAL | Correct legacy logic, blocked by schema mismatch |
| Staff planogram store authorization | Read endpoints accept any authenticated org user | UI shows all returned planograms | `user_store` not used | Legacy org-store tests only | BROKEN | `getAllPlanograms/getPlanogramById` do not check current user assignment |
| Select store and planogram for inspection | Request includes both and backend verifies match | Analyze screen selects planogram and derives store | Relies on legacy store mapping | Inspection tests | PARTIAL | No per-staff `user_store` enforcement |
| Upload shelf image | Authenticated upload with purpose/role checks | Analyze uploads real file | URL stored in Mongo session | Extensive media tests | DONE | `MinioController`; `MinioServiceImpl`; `Analyze.tsx` |
| Store image in object storage | Private MinIO bucket/key namespace and authenticated reads | MediaImage fetches protected blobs | MariaDB image tables not used for inspections | Extensive media tests | DONE | `MediaAccess`; `MinioServiceImpl`; `MediaImage.tsx` |
| Detect products | YOLO model inference exists | Processing UI polls | Inspection persisted in Mongo | Smoke/unit boundary tests only | PARTIAL | `YOLO26Detector.detect`; no full model integration test |
| Crop detections | Bounds-safe crop exists | N/A | N/A | Pipeline tests | DONE | `AnalysisPipeline._crop_image` |
| Generate detected-object embeddings | DINOv2 batch extraction exists behind interface | N/A | Not persisted | Pipeline tests use doubles | PARTIAL | `BaseRecognizer`; `DinoV2Recognizer` |
| Recognize SKU | Cosine matcher with configurable threshold and UNKNOWN result | Results display similarity/product | Results persist in Mongo | Matcher/pipeline tests | PARTIAL | Real-model accuracy/integration not verified |
| Compare with planogram | Quantity/presence comparator implemented | Detailed comparison table | Snapshot stored in Mongo result | Python comparator tests pass where dependency-free | PARTIAL | Row/order/position and configured KPI rules are not evaluated |
| CORRECT classification | No exact CORRECT output; uses `QUANTITY_MATCH`/`EXPECTED_PRODUCT` | Displays raw status | Stored as strings | Comparator tests | MISSING | `core/compliance.py` |
| MISPLACED classification | Explicitly unavailable | UI reports unavailable | `misplacedCount` can be null | Tests assert limitation | MISSING | `placementStatus: UNAVAILABLE` |
| MISSING classification | Product-level missing/shortage exists | Results table displays it | Persisted in compliance snapshot | Comparator tests | DONE | `compare_planogram` |
| EXTRA classification | Extra/excess objects and KPI exist | Results table displays it | Persisted in snapshot | Comparator tests | DONE | `compare_planogram` |
| UNKNOWN classification | Matcher threshold creates UNKNOWN and KPI | Results display unknown objects | Persisted per detection | Matcher/comparator tests | DONE | `CosineMatcher`; `compare_planogram` |
| Annotated result image | Callback can store result URL but worker never renders/uploads one | UI overlays boxes on original image | Mongo field exists | No generation test | PARTIAL | `worker.py` sends dimensions only; `Results.tsx` overlays client-side |
| Detailed inspection result | Session result endpoint returns detections/KPIs/snapshot | Results screen is connected | Mongo `ANALYSIS_SESSION` | Strong read/callback tests | DONE | `GET /api/inspections/{sessionId}`; `Results.tsx` |
| Save inspection history | Each session/result is persisted in Mongo | N/A | Mongo, not MariaDB shelf_check/check_result | Service tests | PARTIAL | Historical planogram/product snapshot is incomplete |
| Retrieve inspection history | Only lookup by known session ID | History screen uses demo data | Repository has no list query | None | MISSING | `History.tsx`; `AnalysisSessionRepository` |
| AI worker failure handling | FAILED callback and manual Kafka offset commit exist | Processing displays failure | Failure stored in Mongo | Callback/worker tests | DONE | `worker.py`; `InspectionServiceImpl` |
| Asynchronous processing | Kafka request and polling flow exist | Processing polls sequentially | Session states in Mongo | Backend and worker tests | PARTIAL | Worker never writes PROCESSING; deployment lacks full stack |
| Inspection/media authorization | Tenant URL ownership and session OrgID checks exist | Authenticated client | Legacy organization-store checks, no user-store checks | Strong ID-tampering/media tests | PARTIAL | Organization isolation good; staff-store isolation missing |
| Dashboard | No summary APIs | Explicit demo metrics | No reporting schema/query | None | PARTIAL | `Overview.tsx` labels data as demo |
| Inspection history UI | No list API | Explicit demo list | Sessions exist in Mongo | None | PARTIAL | `History.tsx` |
| Compliance reports | Single-session snapshot only | Single result view | No aggregate/report persistence | Comparator tests only | PARTIAL | No report endpoints |
| Staff performance | No implementation | No UI | No query/model | None | MISSING | No evidence in source |
| Notifications | No implementation | No UI | No model | None | MISSING | No evidence in source |
| Manual AI correction | Mongo document/repository only | No UI/API/service | `USER_ANNOTATION` collection model | None | PARTIAL | `UserAnnotation`; repository unused |
| Audit logs | Mongo document/repository only | No UI | `SYSTEM_AUDIT_LOG` model | None | PARTIAL | `SystemAuditLog`; repository unused |
| Model version management | Callback records a version string | Results do not expose management | Embedding table can version models but is unused | No lifecycle tests | PARTIAL | `AiResultRequest.aiModelVersion`; worker hardcoded result version |
| Subscription management | Organization plan enum only; legacy usage entity exists | No UI | Plan column exists; usage table removed in new schema | None | PARTIAL | No billing/limit enforcement |
| Docker/deployment completeness | Compose includes Kafka and MinIO only | Vite dev/build works | MariaDB/Mongo must be external | No end-to-end environment test | PARTIAL | `docker-compose.yml`; `HELP.md` |

## Confirmed schema incompatibilities

- `BaseEntity` no longer forces `OrgID`; temporary organization-owned inheritance
  remains on legacy Brand, Category, Product, Planogram, SubCategory, and
  reference-image mappings until P0-002B aligns or removes them.
- Store now maps `OrgID` directly and the legacy `organization_store` runtime
  mapping has been removed. Per-user authorization still needs to consume
  `user_store` in P0-003.
- User refresh fields are now transient compatibility state, so no removed user
  columns are queried. Persistent refresh/rotation remains blocked until P0-005
  implements hashed `user_session` records.
- Product still requires `Item_Code`, SubCategory, and `ReferenceImageUrl`; the
  new schema uses Barcode, Description, thumbnail fields, and `product_image`.
- Planogram still has OrgID and BrandID and omits Description/UpdatedBy; the new
  ownership boundary is `planogram -> store -> organization`.
- Legacy Competitor, SubCategory, and OrganizationUsage JPA entities reference
  tables not present in the canonical schema.

## Verification performed

- Frontend: `npm run lint` passed; `npm run build` passed.
- Backend after P0-002A: compile passed; all 194 tests that do not require the
  live application context passed. The full 195-test run has one environment
  error in `PlanogrambackendApplicationTests.contextLoads` because no MariaDB
  JDBC metadata is available. Hibernate `validate` is therefore not claimed.
- AI worker: dependency-free tests ran, but the complete discovery run could not
  import `requests` and `numpy` in the active Python environment. Therefore the
  full worker suite is not claimed as passing.
- No destructive migration or database reset was executed.
