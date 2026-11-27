# Regression checks

Record date, environment and the tested commit or working-tree state. Earlier
reports live in [archive](archive/README.md); current results live in
[REFACTORING_PLAN.md](REFACTORING_PLAN.md).

## Automated checks

| Directory | Command | Requirements |
| --- | --- | --- |
| `frontend` | `npm ci`, `npm run lint`, `npm run format:check`, `npm run build` | Node 24 / npm |
| `frontend` | `npm run test:ui` | Playwright browser installed |
| `backend/planogram-backend` | `./mvnw test -Dspring.dotenv.enabled=false` | JDK 25; local services for context tests |
| `backend/ai-worker` | `python -m unittest discover -s tests -p 'test*.py'` | Python 3.12 with worker dependencies |

On Windows use `mvnw.cmd`. With Mac Docker, execute the commands inside the
corresponding containers, using `mvn` in the Maven container. See the
[Mac runbook](../backend/planogram-backend/RUN-MAC.local.md).
Read opt-in integration test prerequisites before enabling them.

## Manual checks per affected feature

- Authentication/navigation: valid and invalid login, expired sessions, logout,
  reload/back, unknown routes and each supported role.
- Authorization: organization and assigned-store boundaries through both direct
  API calls and UI; anonymous and unauthorized requests.
- Product: create/edit, duplicate SKU, active state, image upload failures,
  thumbnail changes, image disable and embedding status/retry.
- Planogram: create/edit/reload, repeated SKU blocks, row/order/quantity,
  duplication, date validity and allowed lifecycle transitions.
- Inspection: eligible Store/Planogram, image validation, input retained on
  retryable failure, sequential polling, terminal states and reload recovery.
- Results/history: immutable snapshots, legacy metadata fallback, selection of
  detections/blocks, filters and pagination.
- UX: loading/empty/error states, keyboard, mobile, language switching and stale
  responses when navigating or changing the selected entity.

Use isolated test data and record failures without credentials or tokens.
Playwright's mocked APIs do not replace real storage/model verification.
The [application checklist](APP_E2E_TEST_CASES.md) supplies additional scenarios;
validate each against current feature availability. Earlier SW checklists are
preserved in the archive for comparison.

## Checks without live infrastructure

The backend H2/service/HTTP regression can run without MariaDB/Mongo/Kafka/MinIO:

```sh
sh mvnw test -Dspring.dotenv.enabled=false '-Dtest=*,!PlanogrambackendApplicationTests'
```

This excludes the application context check; opt-in MariaDB integration tests
remain skipped unless their documented environment flag is set. Run the complete
suite against the isolated Docker services separately. CI uses this same split.

For worker lint/format use `python -m pip install -r requirements-dev.txt`,
`ruff check .` and `ruff format --check .` from the worker directory.
Configuration generator tests run from the repository root with
`python3 -B -m unittest discover -s scripts/local-dev -p 'test_*.py'`.

The home video requires an H.264-capable browser. CI installs Google Chrome;
locally select it with `CHROMIUM_EXECUTABLE_PATH` when Chromium lacks the codec.
The video tests still require real playback and keep their existing assertions.

## User-role retirement

Migration 004 is covered by the opt-in MariaDB suite: legacy trial identities are
preserved but disabled, sessions revoked, active users unaffected, and a second
run is safe. Security tests reject creation and JWT claims for the retired role.
UI checks cover the removed route and the supported tenant-role picker.

## Safari / WebKit: Home reveal

```sh
cd frontend
npx playwright install webkit
npx playwright test --config playwright.webkit.config.ts
```

Checks image registration while hovering/scaling, full-analysis toggle, and resize.
