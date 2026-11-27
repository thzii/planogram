# Source cleanup and refactoring

Implemented: 2026-11-11 (Asia/Ho_Chi_Minh).

Follow-up Docker verification and documentation review are recorded in
[FINAL_REVIEW.md](../FINAL_REVIEW.md). That report is the current execution summary;
the baseline history below explains how the refactor was validated.

Existing working-tree work and owner-managed local configuration were preserved.
Application routes, HTTP shapes, SQL schema, snapshot contracts and Kafka callback/
commit semantics remain unchanged. No database migration or volume recreation was
performed.

| Stage | Delivered |
| --- | --- |
| 1 | Baseline checks, architecture rules and current regression checklist |
| 2 | Historical documents archived with links updated; generated output cleaned; fixture/legacy inventory |
| 3 | Non-overwriting local setup generator, Compose template, maintained worker Dockerfile, Mac/Windows guides, CI definition |
| 4 | Product editor/image hooks and view; planogram editor model/hook/view; inspection result hook/presentation/view |
| 5 | Planogram validator, lifecycle policy, config mapper and response assembler |
| 6 | Ordered feature stylesheet imports, frontend formatting commands, strict TypeScript in app and Node config |
| 7 | Worker job handlers, tests/smoke scripts organized, dependency pins, Ruff, legacy caller inventory |

## Verification

Temporary runtimes were prepared outside the repository: Node 24.11.0, Oracle
JDK 25.0.5, Python 3.12.10 and Google Chrome 157.0.8103.51 on macOS ARM64.
Runtime installation did not replace system tools or existing project `.env` files.

| Check | Result |
| --- | --- |
| Frontend lint | PASS |
| Frontend format check | PASS |
| Frontend production build, including strict TypeScript | PASS |
| Playwright desktop/mobile | **94 passed** |
| Backend H2/service/HTTP regression | **348 cases: 342 passed, 6 opt-in integration skips, 0 failures/errors** |
| Worker unit/contract tests | **64 passed**, including 8 new callback/commit and embedding-handler tests |
| Local configuration generator | **3 passed**, using disposable directories |
| Worker Ruff lint and format | PASS |
| Local YOLO checkpoint inference on a blank 448×448 RGB image | PASS; 0 detections. Compatibility smoke only, not accuracy evaluation |
| Compose configuration from the versioned template | `docker compose ... config --quiet`: PASS |
| Documentation local links / diff whitespace | PASS |

The added editor UI regression checks repeated SKU blocks on different shelves,
one-based positions, quantities and preservation of editor state after a failed
write. Existing UI coverage still checks role navigation, store assignments,
request failures, snapshots, filters, keyboard/mobile behavior and home video.

Initial Chromium UI execution passed 90 checks but failed two home video checks
because its H.264 playback was unavailable. The unchanged video assertions passed
with Google Chrome; the final full run includes those tests. CI selects Chrome.

Before backend extraction, the full suite had 349 cases, 6 skips and one context
error: the Docker-only `mariadb-canonical` hostname was unavailable. The final
infrastructure-independent command excludes only `PlanogrambackendApplicationTests`;
its successful result does not claim a live database context check.

## Integration limits and follow-up

- Docker was unavailable during the initial refactor. The subsequent review started all seven existing local services and ran the full
  backend suite against isolated disposable services. New real-photo inspection
  end-to-end and fresh-machine setup remain separate checks.
- CI configuration is authored and syntax checked; hosted GitHub Actions execution
  awaits a push/PR. The Linux ARM CPU worker image is built and tested in the later review;
  GitHub-hosted x86 execution remains pending.
- YOLO model compatibility smoke does not measure recognition or placement quality.
  Real-model shelf regression needs its labeled/manual fixture; DINOv2 cached-model loading was confirmed during the later Docker startup.
  A new real-photo inference/quality benchmark was not performed.
- Dependency pins describe the macOS Python 3.12 environment exercised here;
  transitive packages and container base images are not fully locked.
- Original images and previous recovery/calibration copies remain preserved. See
  [CLEANUP_INVENTORY.md](../CLEANUP_INVENTORY.md) for each keep/remove decision.
- Database schema/automatic migration changes remain a separate task, requiring a
  baseline and rehearsals against copies of the existing databases.

## Structure after refactoring

- Frontend route pages for product setup, planogram authoring and results now only
  bind route state to their feature view. Product asynchronous work is divided
  between editor and image/embedding hooks. Planogram request validation/mapping is
  independent of JSX. Results fetch/polling and presentation labels are separated.
- Styles are split into feature files with entry imports retaining the previous
  global cascade order. This preserves the UI while making ownership explicit.
- Backend service keeps transaction boundaries and write ordering; dedicated
  module collaborators own validation, lifecycle, config mapping and response
  assembly. Service shrank from 1,150 to 564 lines.
- Worker consumer owns Kafka delivery and commit decisions; handlers own image
  decoding, embedding generation and inspection payload construction.
- Unreferenced sample components and the unused `OrganizationUsage` model were
  removed. Existing compatibility routes and their required models remain.

See [TESTING.md](../TESTING.md) for repeatable commands and
[ARCHITECTURE.md](../ARCHITECTURE.md) for development rules.
