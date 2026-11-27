# RetailVision — final source and runtime review

Reviewed: 2026-11-11 (Asia/Ho_Chi_Minh), current local working tree.

## Role retirement follow-up

The supported user roles are now SYSTEM_ADMIN, ADMIN, SALES_MANAGER and
FIELD_AGENT. The retired trial-user role, route/view/styles, role picker and seed
account are removed. Organization subscription plans TRIAL/PREMIUM remain separate.
The obsolete organization usage feature remains absent from the runtime/schema.

Migration 004 revokes legacy trial sessions and preserves affected identities as
disabled FIELD_AGENT accounts before narrowing the database enum. Its MariaDB
regression covers repeated application, account preservation, session revocation
and unaffected active users. The local database was backed up outside the repo
before applying the verified migration; one legacy trial account was disabled.
Historical backups and negative security/migration tests retain the old name.

## Assessment

The agreed structural cleanup is implemented and regression checked. Frontend
route pages delegate to feature hooks/views, backend Planogram responsibilities
are separated, worker handlers have explicit ownership, and the active
documentation is indexed separately from historical evidence.

The project is ready for continued development and local review with the limits
below recorded. This report describes measured checks of this working tree.

## Executed checks

| Area | Result |
| --- | --- |
| Local Compose stack | All 7 services running; MariaDB and MongoDB healthy |
| Backend full suite in isolated Docker services | **352 tests passed, 0 failures/errors, 0 skipped** |
| Worker tests in the existing Linux container | **64 passed** |
| Worker image built from maintained Dockerfile and pinned CPU dependencies | Build PASS |
| Worker tests in that fresh image, network disabled and source read-only | **64 passed** |
| Local YOLO checkpoint on the pinned CPU image | Loaded and inferred on a blank 448×448 RGB image; 0 detections; torch 2.15.0+cpu, CUDA absent |
| Running worker initialization | YOLO and cached DINOv2 loaded; consumer ready on Kafka |
| Frontend Docker lint / format / production build | PASS; no lint warnings/errors |
| Playwright desktop/mobile against the running frontend | **98 passed**, including branding, the removed trial route and the supported-role picker |
| Real local API smoke | Login/me, paged Products/Stores/Planograms/Users, History, Dashboard and logout passed |
| Real local access-control smoke | Anonymous 401; organization ADMIN denied system APIs with 403; tenant header/query spoof did not change product scope |
| Real browser with local ADMIN identity | Product catalog and logo loaded; desktop/mobile reviewed; no page errors or mobile horizontal overflow |
| Local setup generator | 3 disposable-directory tests passed in the preceding refactor |
| Documentation links, fixture hashes and diff whitespace | Checked |

The complete backend run included the application context and opt-in MariaDB
integration tests. MariaDB, MongoDB, MinIO and Kafka test services were created
on a separate temporary Docker network, then removed. Destructive integration
fixtures never targeted the persistent development database. Business data and
owner-managed configuration were preserved; login/logout exercised normal
session persistence.

Screenshots and execution logs are retained locally under
`/private/tmp/retailvision-live-verification-20261111/`. Temporary paths are
verification artifacts rather than project source.

## Source ownership

| Layer | Organization |
| --- | --- |
| Frontend | `app`/layouts bind application behavior; pages bind routes; feature hooks/models/views own product, editor and inspection behavior; shared UI stays independent |
| Backend | Business modules remain intact; Planogram validator, lifecycle policy, config mapper and response assembler support the transaction-owning service |
| Worker | Consumer owns Kafka delivery/commit; handlers own media decoding, embedding generation and inspection payload construction |
| Styling | Tailwind utilities and feature CSS share design tokens; ordered stylesheet imports retain the existing cascade |
| Development | Non-overwriting setup generator, versioned Docker templates, lint/format commands and CI definition |

This review also removed the inactive header/query TenantInterceptor and its
empty commented WebMvc configuration. Verified JWT and worker filters establish
tenant scope. Old unused sample components and the obsolete OrganizationUsage
model were already removed during refactoring.

## Tailwind and CSS decision

Keep the current Tailwind 3 setup. Use utilities for layout, spacing, responsive
variants and simple local states. Use CSS for tokens, reusable surfaces,
animations and complex feature visuals. Keep repeated controls in component
variants, and avoid assigning the same property through competing utility and
unlayered CSS rules on the same element.

This combination is supported by
[Tailwind 3 custom-style guidance](https://v3.tailwindcss.com/docs/adding-custom-styles).
The recommendation follows the existing project structure and verified UI.
A major framework upgrade is separate work.

Feature styles are currently global CSS organized by owner, rather than CSS
Modules. A concrete collision can be migrated incrementally. Some presentation
views are still large; responsibilities are separated without claiming every
component is at its final size.

## Documentation kept for the current source

The [documentation index](../README.md) identifies current setup, architecture,
authorization, database and testing references. The authorization matrix was
rewritten against actual filters/controllers/services, including worker service
identity and currently implemented limits. Optional seed counts are described as
fixture definitions, rather than the contents of an arbitrary existing database.

Eight earlier milestone, roadmap/audit and demo records are retained in
[archive](README.md). Legacy migration evidence remains in
[migration](../migration/README.md). These records preserve decisions; their old
PASS counts and feature status are not current verification.

The placeholder README inside `frontend/public/brand` was removed as requested.
Brand usage is maintained in the [frontend README](../../frontend/README.md).

## Remaining limits

- Existing JWT requests do not re-query organization status on every request.
  Login/refresh checks organization activity. Immediate organization suspension
  enforcement for every issued access JWT remains a separate hardening task.
- Managed media reads are organization-scoped, not store-assignment/operational-
  role scoped. The authorization reference states this explicitly.
- Hosted CI runs on pushes; see [Source checks](https://github.com/thzii/planogram/actions/workflows/checks.yml)
  for the current commit status. The table above records local/Docker checks.
- No real email was sent. A new real-photo inspection through upload, embeddings,
  Kafka, recognition and persisted results was not created in this review.
  Startup, contract tests and a blank-image compatibility smoke do not measure
  detection/recognition/placement accuracy.
- Direct dependencies are pinned; transitive dependencies and base images are
  not a complete immutable environment lock.
- Original manual images, calibration evidence and recovery copies remain
  preserved. Cleanup decisions are documented in
  [CLEANUP_INVENTORY.md](../CLEANUP_INVENTORY.md).

## Brand asset

Final asset: [logo.png](../../frontend/public/brand/logo.png), transparent PNG.
The shared mark is used in the public header/footer, workspace sidebar and favicon;
the RetailVision wordmark remains accessible HTML. Native SVG fallback remains
available if the PNG fails to load. Desktop/mobile branding regression passed.

Generation mode: built-in `imagegen`, followed by one built-in refinement.
The selected generated file was copied into the repository; source generations
remain in the generator library.

<details>
<summary>Generation prompt</summary>

Use case: logo-brand. Create one polished original app icon for RetailVision, a retail shelf inspection and computer vision platform. A compact, exceptionally legible geometric symbol that unites a retail shelf with an abstract eye/letter R using bold negative space, suitable at 24 pixels. Flat editorial identity, restrained architectural geometry, balanced rounded corners, confident simple shapes. Palette from the actual application: deep forest green #244535, warm ivory #F8F7F2, a small muted olive-lime accent #DBE9AD. Use a deep forest rounded-square badge with an ivory main symbol and one olive accent; the area outside the badge must be truly transparent. Center the badge, occupying approximately 90 percent of a square canvas. One mark only, no text, no letters written beside it, no wordmark, no slogans, no mockup, no grid, no shadows, no gradients, no texture, no photographic elements, no watermark. The distinctive negative-space design should read clearly on both an ivory website and a dark forest sidebar. Deliver a crisp high-resolution transparent PNG.

</details>

<details>
<summary>Final refinement prompt</summary>

Refine this exact RetailVision logo while preserving its composition: rounded square forest-green badge, ivory R integrated with eye and two product shelves, small olive-lime iris. Remove every texture, blotch, glow, shading variation and artifact. All filled areas must be perfectly uniform flat solid colors: badge #244535, main symbol #F8F7F2, iris #DBE9AD. Sharp clean vector-like edges with smooth antialiasing, maintain bold readable shapes. Absolutely no gradients, no grain, no lighting, no shadows, no embellishments, no added text. Keep the area outside the badge truly transparent. Production app icon, centered, square canvas.

</details>
