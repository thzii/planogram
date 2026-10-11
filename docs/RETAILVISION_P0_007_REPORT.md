# RetailVision P0-007 Local Development Setup Report

Date: 2026-10-11
Status: **DONE**

## 1. Files changed

- Deployment/configuration: `.gitignore`, backend `.gitignore`, backend and
  worker `.env.example`, backend `docker-compose.yml`, and backend
  `application.yaml`.
- Secret hygiene: the previously tracked worker `.env` is removed from the Git
  index and ignored while the local file remains available at runtime. Historical
  credentials still require owner-controlled rotation before any cutover.
- Runtime configuration: `InspectionProducer`, worker `config.py`, and
  `worker.py` now accept environment-selected Kafka endpoints/topics/groups.
- Development seed: `LocalDevelopmentSeeder` and its focused test.
- Operations: six scripts under `scripts/local-dev` for initialization, status,
  backend/worker startup, non-destructive stop, and canonical database backup.
- Documentation: `RETAILVISION_LOCAL_DEPLOYMENT.md`, this report,
  `RETAILVISION_IMPLEMENTATION_PLAN.md`, and `RETAILVISION_FEATURE_AUDIT.md`.

Ignored local `.env`, backup, virtual-environment, and generated cache files are
not deployment artifacts and must not be committed.

## 2. Containers before and after

Before P0-007, `retail-vision-mariadb`, `retail-vision-kafka`, and
`retail-vision-minio` already existed; the canonical persistent database and
local development MongoDB did not.

After setup:

| Container | Result | Ownership/action |
|---|---|---|
| `retail-vision-mariadb` | Present, stopped | Legacy; not started, written, recreated, or removed |
| `retail-vision-kafka` | Running | Existing container reused |
| `retail-vision-minio` | Running | Existing container reused |
| `retailvision-mariadb-canonical` | Running, healthy | Created by P0-007 |
| `retailvision-mongodb-dev` | Running, healthy | Created by P0-007 |

The legacy `retail-vision-mariadb-data` volume remains attached to the legacy
container. The new databases use `retailvision_mariadb_canonical_data` and
`retailvision_mongodb_dev_data`; no legacy volume is shared.

## 3. Canonical MariaDB configuration

- Image: MariaDB 11.4.13.
- Container/port: `retailvision-mariadb-canonical`, `127.0.0.1:33307`.
- Database/application user: `retailvision_dev` / `rv_dev`.
- Persistence: dedicated named volume.
- ORM mode: Hibernate `ddl-auto=validate`.
- Credentials: generated into ignored local environment files and never added
  to tracked examples, commands, or reports.

## 4. Database import result

The initializer imported `database/schema.sql` only after confirming the target
contained zero tables. Because the canonical file names `retailvision_db`, the
script validates the expected references and substitutes `retailvision_dev`
only in the import stream; it does not edit the canonical schema.

Result: exactly 13 canonical tables. A second initializer run detected the
populated target, skipped import, and passed the same count check.

## 5. Development ADMIN seed

The guarded seed created the ACTIVE organization `org-local-dev`, ACTIVE ADMIN
`dev.admin`, and Store `store-local-demo` / `LOCAL-DEMO`. The password comes
only from an ignored environment variable and is persisted with the existing
PasswordEncoder. Login passed. Rerun behavior was observed without duplicate
creation or password/business-field overwrite. The seeder refuses a JDBC
database name other than exactly `retailvision_dev`.

## 6. Startup results

| Component | Result | Evidence boundary |
|---|---|---|
| Canonical MariaDB | PASS | Healthy; 13 tables |
| Development MongoDB | PASS | Healthy; local persistent target |
| Backend | PASS | Hibernate validation and application startup completed |
| ADMIN login | PASS | Authenticated as the seeded ADMIN |
| Kafka | PASS | Development topics visible through the existing broker |
| MinIO | PASS | Authenticated private dev-bucket upload and read returned the original object |
| AI worker | PASS | Real YOLO/DINOv2 models loaded and consumer started |
| Frontend startup/build | PASS | Vite dev server returned HTTP 200; production build completed |
| Browser-rendered frontend smoke | NOT RUN | Not required to claim deployment readiness; no Full AI E2E claim added |

## 7. Health and safety checks

- Both task-owned database containers report healthy.
- Initialization is idempotent and rejects a partially initialized table set.
- Shared Kafka/MinIO resources are never automatically recreated or deleted.
- The dev bucket/topic/group isolate new traffic from legacy usage.
- Atlas is not the configured development write target.
- No P0-006 migration, destructive schema action, volume removal, or
  `docker compose down -v` was run.

## 8. Daily startup

From the repository root:

```powershell
& '.\scripts\local-dev\Initialize-RetailVisionLocal.ps1'
```

Then use separate terminals:

```powershell
& '.\scripts\local-dev\Start-RetailVisionBackend.ps1'
& '.\scripts\local-dev\Start-RetailVisionWorker.ps1'
npm run dev
```

Open `http://localhost:5173`. Full setup, verification, stop, backup, and
recovery commands are in `RETAILVISION_LOCAL_DEPLOYMENT.md`.

## 9. Remaining blockers

There is no blocker for repeatable local development startup. The following are
outside P0-007 and remain explicit:

- browser-rendered verification was not run in this slice;
- recognition-quality benchmarking and placement-aware block compliance remain
  incomplete under P0-AI-E2E/P3-002;
- legacy cutover remains NO-GO until P0-006 exception ownership, media, and
  credential-rotation decisions are approved.

## 10. Decision

P0-007 is **DONE**. The local system can be restarted without manually rebuilding
the canonical database, while legacy MariaDB, historical Atlas data, existing
Kafka/MinIO containers, and their source data remain protected.
