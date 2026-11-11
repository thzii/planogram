# Cleanup decisions — 2026-11-11

## Source and generated output

| Item | Decision | Reason |
| --- | --- | --- |
| Backend/frontend/worker test source | Keep | Regression coverage for the refactor |
| `target`, `dist`, `test-results`, Python caches | Generated, ignored | Recreated by build/test; retain failure evidence before cleanup |
| `.tmp/source-cleanup-*` | Keep locally, ignored | Recovery copies from earlier cleanup |
| `.tmp/detector-calibration` | Keep locally, ignored | Calibration evidence rather than disposable build output |
| Other `.tmp` review/debug images | Keep locally pending inventory | Some may be unique manual fixtures |
| `backend/testdata` | Keep with manifest | 13 original images; manual purpose still unclassified |
| Unreferenced `AIStatus`, `AnalysisPanel`, `DetectionBox` | Remove | No application imports; stale sample UI |
| Home scene image constants | Move into home feature | Used by `ShelfExplorer`; original asset paths preserved |

## Database and legacy

| Item | Decision | Reason |
| --- | --- | --- |
| `database/schema.sql` | Keep | Current 14-table clean-install schema and schema tests |
| `database/schema.local.sql` | Keep locally | Existing Compose mount; generator creates a dev-database copy only when absent |
| `database/seeds` / `seed-demo.py` | Keep | Repeatable demo data setup |
| `database/demo-overview.sql` | Keep as optional helper | Read-only DBeaver queries; no runtime dependency |
| Legacy SQL dump / `002_legacy_*` | Keep together | Migration remains deferred; source evidence and preflight/verification scripts are linked |
| `001_add_product_reference_images.sql`, `003_add_password_reset_token.sql` | Keep | Manual upgrade history; application does not automatically run them |
| `database/legacy-media` and media migration tool | Keep | Tool has explicit migration behavior and tests; documentation remains necessary |
| Deprecated subcategory/competitor models and services | Keep | Existing compatibility routes and planogram DTOs still reference them |
| `organization/entity/OrganizationUsage` | Remove | No production caller; obsolete model, absence remains covered by isolation test |
| Retired `TenantInterceptor` and empty `WebMvcConfig` | Remove | Interceptor registration was commented out; security filters own tenant context |

Schema migrations are separate from file cleanup. A future runner needs a
baseline matching each existing database, upgrade rehearsals on disposable
copies, and verification of SQL/Mongo consistency. The refactor does not apply
SQL or recreate volumes.

## Documentation and scripts

Eight earlier SW/baseline/roadmap/audit/demo records live in [archive](archive/README.md). Current
commands/checks live in [TESTING.md](TESTING.md), with executed runtime evidence in
[FINAL_REVIEW.md](FINAL_REVIEW.md). Roadmap/audit documents have a
historical notice; their earlier PASS counts are not new results.

Keep startup/stop/status/backup PowerShell scripts for Windows. Keep
`Create-SystemAdmin.ps1` together with its `SystemAdminPasswordHasher.java`
helper. Docker setup now has a versioned override template and `Dockerfile.dev`;
existing owner-managed local overrides remain untouched.

The shared generated logo is `frontend/public/brand/logo.png`; it is used by the
brand component and favicon. The setup placeholder `frontend/public/brand/README.md`
was removed as requested. Brand usage is documented in the frontend README.

## Retired user role

The trial user role, its route/view/styles, role picker option and seed account
have been removed. Migration 004 preserves legacy accounts in a disabled
FIELD_AGENT state and revokes their sessions. Only four current roles remain.
Historical dumps/documents and negative migration/security tests retain the old
name as evidence; they do not enable it at runtime. The unused generated Maven
HELP document was removed in favor of the maintained setup/authorization docs.
