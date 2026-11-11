> Historical record: describes an earlier implementation stage. Status, test counts
> and feature availability are not verification of the current source. See
> [the refactoring record](../REFACTORING_PLAN.md) for current checks.

# RetailVision SW-007 Software E2E Report

Date: 2026-10-12
Scope: software stabilization and baseline-freeze readiness only
Overall result: **CONDITIONAL READY**

## 1. Environment and source inventory

The application is built from the following source tree:

- `frontend/`: React 19.2, TypeScript 6.0, Vite 8.2.
- `backend/planogram-backend/`: Java 25, Spring Boot 4.1.1.
- `backend/ai-worker/`: Python 3.12 worker with YOLO and DINOv2.
- `scripts/local-dev/`: the supported root-level initialization, status,
  start, stop, and backup commands.

Verified local infrastructure:

| Service | Container/port | Result |
|---|---|---|
| Canonical MariaDB | `retailvision-mariadb-canonical`, 33307 | PASS; healthy; exactly 13 canonical tables |
| Development MongoDB | `retailvision-mongodb-dev`, 37018 | PASS; healthy |
| Kafka | `retail-vision-kafka`, 9092 | PASS; inspection and embedding jobs consumed |
| MinIO | `retail-vision-minio`, 9000/9001 | PASS after credential reconciliation; existing named data volume preserved |
| Backend | 8080 | PASS; Hibernate validation completed |
| Frontend | 5173 | PASS; development server and production build |
| AI Worker | one logical `.venv` launcher/interpreter process tree | PASS; one consumer configuration, real models loaded |

No database, bucket, collection, or persistent volume was reset or deleted.
Local `.env` values and authentication tokens were not printed.

## 2. Live E2E data

The rehearsal used isolated identifiers and retained them so restart persistence
could be verified:

| Resource | Identifier |
|---|---|
| Store | `40a4b220-0520-4661-a6b0-f7a1685e30b7` / `SW007-1012094056` |
| Product | `aed22f9e-24b9-45d4-91a6-7070e2e63e88` / `SW007-SKU-1012094056` |
| Planogram | `667167f4-5de5-4a81-8120-a6ea37103d5a` / `SW007-PL-1012094056` |
| Duplicated Planogram | `626eac65-3c4a-4088-8a63-2c63866c2edf` (DRAFT) |
| Inspection | `0c72a48c-486e-4c66-a363-c27eb4f7ac0a` |

## 3. Business-flow checkpoints

| Flow | Result | Evidence |
|---|---|---|
| Login, `/auth/me`, refresh rotation, logout | PASS | ADMIN identity was organization-bound; refresh worked; refresh after logout returned 401 |
| Store create/edit/deactivate/reactivate | PASS | Persisted canonical fields; duplicate Store Code returned 409 |
| Product create/edit/deactivate/reactivate | PASS | Persisted organization-scoped SKU; duplicate SKU returned 409 |
| Two reference-image uploads | PASS | Both objects and image rows persisted in the private organization namespace |
| Embedding lifecycle | PASS | Both images reached persisted READY through Kafka and the real DINOv2 worker |
| Thumbnail/image lifecycle | PASS | Active thumbnail selected; second image became INACTIVE; inactive thumbnail selection returned 409 |
| Planogram create/reload | PASS | Two rows, three ordered 1-based blocks, and repeated ProductID reloaded unchanged |
| Planogram duplicate/lifecycle | PASS | Copy received new IDs and DRAFT status; invalid DRAFT-to-EXPIRED transition returned 409; source activated |
| Inspection technical pipeline | PASS | Snapshot saved, Kafka consumed, real worker callback persisted COMPLETED with comparator 2.0.0 |
| Results contract | PASS | Three expected blocks and terminal result returned by the existing Results API |
| History | PASS | Store + Planogram + COMPLETED filters returned the session; pagination size 1 remained valid |
| Immutable snapshot | PASS | Temporary Store/Product/Planogram renames did not alter historical labels, comparator, or score; current data was restored |
| Dashboard | PASS | Store-scoped totals matched the single isolated completed session before and after restart |
| Restart/persistence | PASS | All four containers and all three app processes were stopped/restarted without volume removal; SQL, Mongo, MinIO media, History, and Dashboard data remained available |
| Browser UI automation | NOT RUN | Chrome automation could not recover a minimized/user-input window and the in-app browser provider was unavailable |

The inspection used `_smoke_bus.jpg`, not a labeled shelf image matching the
test Planogram. The worker completed with zero detections, three expected
blocks, zero observed blocks, and a block score of `0.0`. This is a technical
integration PASS only; recognition and placement accuracy are **not** claimed.

## 4. Critical issue found and remediated

An existing MinIO container had a root password different from the ignored
backend `.env`. Product-image upload therefore returned a safe 500 while MinIO
reported `SignatureDoesNotMatch` server-side.

- The existing named MinIO data volume was preserved.
- The local container configuration was reconciled; uploads, authenticated
  reads, embeddings, inspection media, and post-restart reads then passed.
- `Initialize-RetailVisionLocal.ps1` now detects credential drift before
  starting an existing MinIO container and fails with a safe remediation
  message. It does not print either credential or automatically remove data.

## 5. Regression results

| Verification | Result |
|---|---|
| Backend full suite | PASS: 315 tests, 0 failures, 0 errors, 6 opt-in skips |
| Hibernate canonical validation/application context | PASS against the running canonical MariaDB |
| AI Worker suite | PASS: 69/69 |
| Frontend lint | PASS |
| Frontend production build | PASS |
| Root initialization rerun | PASS; idempotent with the reconciled containers |
| `git diff --check` | See final task handoff; no whitespace errors expected |

The six backend skips are explicit fixture-dependent integration checks and
were not represented as executed tests.

## 6. Exact startup and shutdown

From the repository root in PowerShell:

```powershell
& '.\scripts\local-dev\Initialize-RetailVisionLocal.ps1'
```

Then use three terminals:

```powershell
& '.\scripts\local-dev\Start-RetailVisionBackend.ps1'
& '.\scripts\local-dev\Start-RetailVisionWorker.ps1'
& '.\scripts\local-dev\Start-RetailVisionFrontend.ps1'
```

Wait for the Backend started message, `Worker is ready`, and the Vite local URL.
Use `Ctrl+C` in those three terminals to stop the application. To stop only the
task-owned databases without deleting data:

```powershell
& '.\scripts\local-dev\Stop-RetailVisionLocal.ps1'
```

To also stop the shared Kafka and MinIO containers, still without deleting any
container or volume:

```powershell
& '.\scripts\local-dev\Stop-RetailVisionLocal.ps1' -IncludeShared
```

Verified user-facing URLs:

- Frontend/Login: `http://127.0.0.1:5173/login`
- Dashboard: `http://127.0.0.1:5173/overview`
- Stores: `http://127.0.0.1:5173/stores`
- Products: `http://127.0.0.1:5173/products`
- Planograms: `http://127.0.0.1:5173/planograms`
- Analyze: `http://127.0.0.1:5173/analyze`
- History: `http://127.0.0.1:5173/history`
- SW007 Results: `http://127.0.0.1:5173/results/0c72a48c-486e-4c66-a363-c27eb4f7ac0a`
- Backend API base: `http://127.0.0.1:8080/api`
- MinIO console: `http://127.0.0.1:9001`

## 7. Manual browser checklist

Browser-specific status (API PASS does not override this matrix):

| Browser flow | Status |
|---|---|
| A — Login, navigation, route/404/403 presentation | NOT RUN |
| B — Store forms, dialogs, filters, and feedback | NOT RUN |
| C — Product preview, thumbnail, embedding and Catalog presentation | NOT RUN |
| D — Planogram Builder, preview, filters, dialogs, and lifecycle feedback | NOT RUN |
| E — Analyze preview, submit lock, Processing refresh, and recovery UX | NOT RUN |
| F — Results overlays/responsiveness and History-to-Results navigation | NOT RUN |
| G — Dashboard filters, charts, empty/error states, and responsiveness | NOT RUN |

Use `http://127.0.0.1:5173` and the seeded ADMIN credentials from the ignored
`backend/planogram-backend/.env`.

1. Log in; refresh the page; confirm the authenticated shell and role-aware
   navigation remain visible. Log out once and confirm protected routes return
   to Login, then log in again.
2. Open Stores. Search for `SW007-1012094056`, open details, edit a harmless
   field and restore it, and verify status controls and feedback.
3. Open Products. Search for `SW007-SKU-1012094056`; verify one ACTIVE READY
   thumbnail and one INACTIVE image. Open management, refresh, and confirm the
   persisted states are unchanged.
4. Open Planograms. Filter by the SW007 Store, open
   `SW007-PL-1012094056`, and verify two shelves with blocks `(1,1)`, `(1,2)`,
   and `(2,1)`. Confirm Preview and edit navigation. Verify the copy is DRAFT.
5. Open Analyze. Select the SW007 Store and ACTIVE Planogram, choose a valid
   image under 1 MiB, verify preview, submit once, and confirm a session-ID URL.
   Do not treat polling timeout as FAILED.
6. On Results, verify original image loading, the persisted terminal state,
   comparator 2.0.0, expected block cards, quantity metric separation, and
   responsive layout. A new fixture may legitimately have a different score.
7. Open History. Filter by Store, Planogram, COMPLETED, and date; change pages;
   open a result and refresh the detail URL.
8. Open Dashboard. Apply the SW007 Store and date range. Verify real counts,
   trend charts, recent Inspection link, loading/error/retry states, and no mock
   numbers. Confirm narrow-width layout manually.
9. Check the browser console and network panel for uncaught errors, duplicate
   submit calls, overlapping polling, or repeated unauthorized refresh loops.

## 8. Remaining blockers

### Critical

- None found in the API/data/AI technical path after the MinIO configuration
  remediation.

### Medium

- Browser E2E is NOT RUN; visual navigation, responsive behavior, overlays,
  and user-facing feedback still require the checklist above.
- No labeled shelf fixture was used, so recognition and placement accuracy are
  outside this readiness claim.
- The asynchronous publish/heartbeat/retry/idempotency hardening remains
  P3-006 and is not silently included in SW-007.

### Deferred

- Organization/Staff/Role management UI, legacy migration cutover, reporting,
  annotated-image generation, and AI quality tuning remain outside the
  Software baseline.

## 9. Readiness recommendation

**CONDITIONAL READY — do not create a freeze tag yet.**

The supported local Software stack, canonical persistence, security lifecycle,
business APIs, real embedding/inspection worker path, restart persistence, and
regression suites are ready for a controlled demo. Complete the manual browser
checklist on the demo machine and record its evidence before declaring the
Software baseline frozen. A labeled dataset is separately required before any
AI accuracy claim.
