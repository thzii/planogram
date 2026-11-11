> Historical record: describes an earlier implementation stage. Status, test counts
> and feature availability are not verification of the current source. See
> [the refactoring record](../REFACTORING_PLAN.md) for current checks.

# RetailVision Software Baseline

Candidate date: 2026-10-12
Candidate status: **CONDITIONAL READY (not frozen or tagged)**

## Baseline scope

This candidate freezes the Software contracts already implemented for the
Business Demo:

- seeded ADMIN authentication, refresh rotation, logout, JWT organization and
  Store authorization;
- Store management with non-destructive active status;
- Product catalog and registration, canonical Brand/Category references,
  multi-image metadata, thumbnail, and persisted embedding lifecycle;
- Store-owned Planogram Builder, ordered 1-based SKU blocks, duplicate, and
  explicit status lifecycle;
- inspection creation, immutable snapshot, Kafka/worker callback lifecycle,
  Results v2, paginated History, and real Dashboard analytics;
- canonical 13-table MariaDB schema, MongoDB inspection/config documents,
  private MinIO media, and isolated local Kafka topics/group.

The contract does not include Organization registration, Staff/Role management
UI, legacy cutover, exports/reports, annotated-image generation, AI model
tuning, or a placement-accuracy guarantee.

## Supported repository layout

- `frontend/`
- `backend/planogram-backend/`
- `backend/ai-worker/`
- `scripts/local-dev/`
- `docs/`

The root `README.md` is the startup and troubleshooting authority. The
canonical relational contract remains
`backend/planogram-backend/database/schema.sql`; Hibernate must use `validate`,
never `create` or `update`.

## Supported local runtime

- Java 25 and Maven Wrapper.
- Node.js 24 / npm 11.
- Python 3.12 with `backend/ai-worker/.venv`.
- Docker Desktop Linux containers.
- MariaDB canonical port 33307, MongoDB dev port 37018, Kafka port 9092,
  MinIO ports 9000/9001, Backend 8080, Frontend 5173.
- Exactly one logical AI Worker process tree for the configured development
  consumer group during a demo.

Initialize and run from the repository root exactly as documented in the root
README. Secrets remain only in ignored `.env` files.

## Frozen contracts after approval

After the remaining browser gate passes, changes to the following require an
explicitly reviewed task and matching regression evidence:

- public REST request/response shapes and error envelope;
- JWT-derived Organization and Store authorization rules;
- canonical MariaDB DDL and JPA mappings;
- Inspection snapshot/result/history version semantics;
- Block Compliance v2 persisted output semantics;
- Kafka topic payload contracts and callback authentication;
- MinIO organization namespace and authenticated media URLs;
- primary route names and Business Demo navigation.

Bug fixes may remain minimal and backward compatible. AI research may change
model artifacts and evaluated algorithms only through versioned contracts; it
must not silently rewrite historical results or Software APIs.

## Verification baseline

- Backend: 315 tests PASS, 0 failures, 0 errors, 6 explicit opt-in skips.
- AI Worker: 69 tests PASS.
- Frontend: lint PASS; production build PASS.
- Hibernate validation: PASS against canonical MariaDB with 13 tables.
- Live technical flow: login through Product embeddings, Planogram, Inspection
  COMPLETED, Results contract, History, Dashboard, and full restart persistence
  PASS.
- Browser UI: NOT RUN because the available automation runtimes could not
  control a usable browser session.
- Placement accuracy: NOT EVALUATED because the rehearsal image was unlabeled
  and did not match the authored Planogram.

Full evidence and the exact browser checklist are in
`docs/archive/RETAILVISION_SW007_E2E_REPORT.md`.

## Freeze decision gate

Do not create a release tag or announce Software freeze until all items below
are recorded as PASS:

1. Execute the SW-007 manual browser checklist on the intended demo machine.
2. Confirm no critical console/network/UI failure across Login, Store, Product,
   Planogram, Analyze, Results, History, and Dashboard.
3. Re-run frontend build and the full backend/worker regression if any critical
   browser defect is fixed.
4. Confirm the demo starts with one worker and the intended canonical local
   infrastructure, without legacy database or Atlas connections.
5. Record the approved Git commit and create a tag only as a separate,
   explicitly authorized action.

Until those gates close, the correct classification is **CONDITIONAL READY**,
not DONE and not a frozen release.
