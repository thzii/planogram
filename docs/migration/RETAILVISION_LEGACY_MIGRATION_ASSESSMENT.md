# RetailVision Legacy Migration Assessment

Assessment date: 2026-10-10

## Decision

Classification: **B — preserve-and-migrate, pending owner decisions**.

The archived dump at
`backend/planogram-backend/database/legacy/retailvision_legacy_20260927.sql` is
documented as historical seed data and, by itself,
would not justify a migration. The stopped local MariaDB and MinIO volumes plus
the configured MongoDB contain data created after that dump, however. Importing
the archived dump or replacing these stores with new seed data would lose or detach
that newer data. No production write, source-table update, schema mutation, or
object copy was performed during this assessment.

P0-006 remains PARTIAL until the unresolved ownership/media decisions below are
approved. P0-006A has now completed the guarded migration twice against
disposable copies. P0-006B repeated the rehearsal and normalized every known
exception; see `RETAILVISION_P0_006B_FINAL_REHEARSAL_REPORT.md` and its CSV
manifest.

## Sources inventoried

| Source | Evidence | Assessment |
|---|---|---|
| Root legacy dump | 13 legacy tables; 6 organizations, 12 users, 12 stores, 27 products, 7 planograms, and 25 planogram products | Historical seed baseline; no Product or competitor reference-image URLs |
| Local MariaDB volume | Same legacy model, but 31 products and 14 `product_reference_image` rows; four Products were created after the dump | Contains post-dump data and must not be overwritten if it is still required |
| Local MinIO volume | 90 non-system files across the configured public/private buckets | Object bytes exist outside SQL and require explicit accounting |
| Configured MongoDB | 48 `ANALYSIS_SESSION`, 12 `PLANOGRAM_CONFIG`, one audit log, and one annotation | Remains the authoritative inspection/document store; preserve in place or snapshot, not relationally migrate |
| Existing migration 001 | Creates/backfills legacy `product_reference_image` | Legacy-only prerequisite; it does not target canonical `product_image` |
| Legacy media migration tool | Read-only inventory plus guarded public-to-private object copy/update | Reusable only after isolated E2E verification and backup |

The repository contains no Mongo dump or MinIO export. The SKU-110K dataset is
model-training data, not RetailVision tenant/catalog seed data.

## Integrity and conflict findings

- Existing SQL foreign keys are internally consistent for Product, Planogram,
  and PlanogramProduct ownership; no cross-organization references were found.
- Canonical uniqueness preflight found no duplicate `(OrgID, SKU_Code)`,
  `(StoreID, Code)`, global BrandName, or global CategoryName.
- Eleven Stores have exactly one `organization_store` owner. `store-004` has no
  owner and no Planogram, so canonical `store.OrgID NOT NULL` cannot be populated
  without an explicit keep/drop/owner decision.
- The legacy SYSTEM_ADMIN has a non-null organization. Canonical authentication
  requires SYSTEM_ADMIN `OrgID = NULL`.
- Two users contain raw legacy refresh tokens. They must be revoked, not copied
  into `user_session`; users must sign in again.
- There is no legacy `user_store` assignment source. Staff assignments cannot be
  inferred safely from organization membership or activity.
- All 14 reference-image rows belong to the same organization as their Product,
  but use `http://localhost:9000` legacy URLs and have no canonical ObjectKey,
  MIME type, file size, status, or audit actor. They cannot be inserted directly
  into canonical `product_image`.
- Seventy-four organization/store/catalog rows have no legacy audit-actor
  columns. Canonical nullable audit fields must remain null unless an owner
  approves a documented synthetic actor policy.
- Mongo documents are not a mirror of the root SQL dump: only two of three
  AnalysisSession organizations, one of three AnalysisSession planograms, and
  none of the 12 PlanogramConfig planogram IDs exist in the dump. These records
  must be preserved as historical documents; missing relational parents must not
  be fabricated merely to satisfy joins.
- P0-006B determined that the previous 402-count was not 402 missing real
  Products: 398 references are the literal UNKNOWN sentinel and seven have no
  ProductID. There are four missing real-looking AnalysisSession Product
  occurrences across two IDs. PlanogramConfig separately has 35 missing
  allowed-product occurrences across 11 distinct IDs.

## Proposed relational mapping

| Legacy source | Canonical target | Rule |
|---|---|---|
| `organization` | `organization` | Preserve OrgID and profile/status/plan; new audit/contact-name fields remain null unless backed by source data |
| `store` + `organization_store` | `store` | Preserve StoreID; copy the single active owner into OrgID; block ambiguous or unowned Stores |
| `user` | `user` | Preserve UserID, password hash, role and profile; set SYSTEM_ADMIN OrgID null; never copy raw refresh-token columns |
| no source | `user_store` | Do not infer; seed only from an owner-approved assignment list |
| tenant `brand` | global `brand` | Preserve BrandID because names are globally unique in the assessed source; remove OrgID |
| tenant `category` | global `category` | Preserve CategoryID because names are globally unique in the assessed source; remove OrgID |
| `product` | `product` | Preserve ProductID, OrgID, SKU, name, BrandID, CategoryID and active state; drop SubCategory relation; Item_Code-to-Barcode requires owner confirmation |
| `product_reference_image` and MinIO | `product_image` and private MinIO keys | Copy/verify bytes first, then insert stable image IDs, managed URL/ObjectKey and verified metadata; never invent ObjectKey values |
| no source | `product_image_embedding` | Regenerate through the normal embedding lifecycle after verified ProductImage migration |
| `planogram` | `planogram` | Preserve PlanogramID and StoreID; ownership derives from Store; remove legacy OrgID/BrandID; preserve dates/status/creator |
| `planogram_product` | `planogram_product` | Preserve block IDs/product/row/order/quantity/position; do not introduce the removed Product uniqueness constraint |
| legacy refresh fields | `user_session` | No migration; revoke and require login |
| SubCategory/competitor/usage tables | no relational target | Archive in the source backup; do not add non-canonical tables |
| Mongo collections | Mongo collections | Preserve/snapshot without SQL conversion; separately document orphan historical references |

## Required decisions before a write-capable migration

1. Confirm whether the stopped local MariaDB/MinIO volumes and configured MongoDB
   are authoritative project data or disposable demo data.
2. Decide the owner or disposition of `store-004`.
3. Provide the intended staff-to-Store assignments, or accept an empty
   `user_store` table and the resulting staff access restrictions.
4. Decide whether legacy Item_Code has Barcode semantics. Default is not to map it.
5. Approve preservation of Mongo historical records whose SQL parents no longer
   exist; do not create fake Organizations or Planograms.
6. Approve the legacy-media copy after every required MinIO object is classified
   and its destination key/checksum is verified.

## Dry-run, verification, and rollback plan

The transformation dry-run is **RUN with quarantines**. It used a read-only
volume clone of local MariaDB as source, an unchanged canonical MariaDB 11.4
target, a MinIO volume clone, and a backup/restored MongoDB copy. Accepted rows
were migrated once; the second run inserted zero rows and produced identical
checksums. Hibernate validation, repository integration, and the full backend
suite passed. Unresolved records were reported rather than guessed.

Before a future dry-run:

1. Take a timestamped MariaDB logical backup, MongoDB/Atlas snapshot, and MinIO
   bucket mirror/inventory. Record checksums and source counts.
2. Restore all sources into isolated infrastructure. Never point migration code
   at the live source, and keep Hibernate at `ddl-auto=validate`.
3. Import the unchanged canonical schema into a separate target database.
4. Run preflight conflict queries and stop on unowned Stores, duplicate global
   catalog names, duplicate organization SKU, cross-organization references,
   missing media, or unresolved actor decisions.
5. Migrate in FK order: Organization, global catalog, User, Store, Product,
   verified ProductImage, Planogram, PlanogramProduct, then approved UserStore.
6. Compare per-table accepted/rejected/quarantined counts, run FK and tenant
   isolation checks, Hibernate validation, repository integration tests, and the
   backend regression suite.
7. Run the exact migration a second time. It must produce zero new rows and no
   changed checksums; otherwise it is not idempotent.
8. Cut over only by changing deployment configuration after approval. Rollback
   restores the previous configuration to the untouched source stores; never
   reverse-mutate the source from partially migrated target data.

## Stop condition

Do not cut over or run against source systems until all six decisions are
resolved. P0-006A proves only the accepted/quarantined mapping on disposable
copies, and P0-006B confirms that repeating it does not resolve approval or
credential blockers. If the owner declares every local SQL/MinIO/Mongo record disposable,
P0-006 may instead be closed as N/A and replaced with a small canonical demo seed.
