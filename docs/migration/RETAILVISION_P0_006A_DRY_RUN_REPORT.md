# RetailVision P0-006A dry-run report

Run date: 2026-10-10

## Outcome

P0-006A preparation and disposable dry-run are complete. The migration is
idempotent for every accepted relational row and verified media reference, but
the cutover recommendation is **NO-GO** until the data owner resolves the
quarantined Store, staff assignments, historical Mongo orphans, and credential
rotation. No source MariaDB, MongoDB, or MinIO data was updated or deleted.

## Source inventory and conflict resolution

The stopped local MariaDB volume was cloned read-only and used as the source of
truth. It contains 6 Organizations, 12 Users, 12 Stores, 14 Brands, 11
Categories, 31 Products, 14 product reference images, 7 Planograms, and 25
PlanogramProduct rows. This retains the four Products absent from the 27-Product
archived dump. All canonical uniqueness and cross-organization blocking checks
returned zero.

Verified mapping decisions:

- All accepted Organization, User, Product, Planogram, and PlanogramProduct IDs
  are preserved. Eleven Store IDs are preserved through their single active
  owner relationship.
- `store-004` has zero active owners and is quarantined. No OrgID was assigned.
- SYSTEM_ADMIN keeps its UserID but receives canonical `OrgID = NULL`.
- The source has no staff-to-Store assignment evidence; `user_store` remains
  empty.
- Two raw refresh tokens are discarded; `user_session` remains empty and those
  users must sign in again.
- Of 31 Products, 29 have a nonblank and distinct `Item_Code`, zero values look
  like an 8â€“14 digit barcode, two are blank, and only one equals `SKU_Code`.
  Therefore the verified legacy `SKU_Code` is retained, `Item_Code` is not used
  as SKU or Barcode, and all canonical Barcode values remain null.
- Tenant Brand/Category IDs and names are preserved as global rows because the
  source contains no global name collisions. Legacy OrgID is not migrated for
  these tables.
- SubCategory, competitors, organization usage, and other non-canonical rows
  remain in the source backup and are not silently discarded from that backup.

## Relational dry run and idempotence

The unchanged canonical schema was imported into a separate MariaDB 11.4
target. Run 1 inserted:

| Canonical table | Inserted | Quarantined/not migrated |
|---|---:|---:|
| organization | 6 | 0 |
| user | 12 | 0 |
| store | 11 | 1 (`store-004`) |
| brand | 14 | 0 |
| category | 11 | 0 |
| product | 31 | 0 |
| product_image | 14 | 0 |
| planogram | 7 | 0 |
| planogram_product | 25 | 0 |
| user_store | 0 | no source evidence |
| user_session | 0 | 2 raw tokens intentionally revoked |

Run 2 inserted zero rows in every table. A third zero-insert validation was run
after strengthening partial-target conflict checks. Exact counts and SHA-256
row-set digests from verification runs 1 and 2 were identical. Foreign keys
were enabled, and all eight checks for missing parents, tenant mismatches,
SYSTEM_ADMIN ownership, inferred Barcode, and media ObjectKey ownership returned
zero violations.

The migration detects a partial target before inserting: conflicting preserved
IDs and canonical unique-key collisions abort the run instead of being skipped.
Unowned or unverified records are reported as quarantine exceptions.

## MinIO reconciliation

The stopped MinIO volume was copied with a read-only source mount. Initial media
inventory found 4 Product thumbnails and all 14 product-reference rows eligible;
all 18 were readable and passed image validation. Across SQL and MongoDB, the
first copy run produced 58 unique private objects for 78 eligible references,
verified all 78 by byte length and SHA-256 readback, and conditionally updated
78 references on the disposable SQL/Mongo copies. Shared source objects explain
why reference count exceeds unique copy count.

The second media run copied zero objects and updated zero references; 83
references were already private (78 migrated plus 5 already managed). The
initial inventory identified 5 true unreferenced legacy objects. After URL
rewrites, the tool reports 63 old public objects as unreferenced; 58 are the
expected retained source copies and 5 are the original orphans. No source object
or bucket policy was deleted or changed. Canonical SQL contains only relative
`/api/media/files/...` URLs and verified `organizations/...` ObjectKeys, never a
hardcoded `localhost:9000` production URL.

Ten Mongo image URLs reference missing MinIO objects, two references belong to
the absent `org-id-001`, and one URL uses an unsupported external endpoint.
These 13 references were not rewritten and remain explicit exceptions. Because
of them, media reconciliation correctly remains partial and public legacy access
is not safe to disable.

## MongoDB preservation and historical references

The configured MongoDB was read into a disposable backup/restore. The copy kept
48 `ANALYSIS_SESSION`, 12 `PLANOGRAM_CONFIG`, one `SYSTEM_AUDIT_LOG`, and one
`USER_ANNOTATION`; the source was never updated or deleted.

Against the migrated canonical target:

| Collection/reference | Resolved | Orphan | Unresolved/missing | Ownership conflict |
|---|---:|---:|---:|---:|
| AnalysisSession OrgID (48 docs) | 47 | 1 | 0 | 0 |
| AnalysisSession StoreID | 7 | 5 | 36 | 0 |
| AnalysisSession PlanogramID | 43 | 5 | 0 | 0 |
| AnalysisSession detected ProductID references | 3 | 402 | 7 | 0 |
| PlanogramConfig OrgID (12 docs) | 11 | 1 | 0 | 0 |
| PlanogramConfig PlanogramID | 0 | 12 | 0 | 0 |
| PlanogramConfig allowed ProductID references | 0 | 35 | 0 | 0 |

Historical reads should treat Mongo snapshots as authoritative history: render
the stored IDs/detection snapshot and return nullable `currentResource` metadata
when a live SQL parent is absent. They must not require a successful current SQL
join and must not synthesize SQL Organizations, Stores, Products, or Planograms.

## Verification results

- Migration SQL preflight: PASS; all blocking counts zero, exceptions reported.
- Relational migration run 1: PASS for accepted rows; one Store quarantined.
- Relational migration run 2: PASS; zero inserts and identical verification
  output/checksums.
- Media run 1: PARTIAL as designed; 78 verified/updated, 10 missing-object
  failures, 2 ambiguous-owner references, 1 external URL skipped.
- Media run 2: PARTIAL as designed; zero copies/updates, the same unresolved
  references remain.
- Hibernate `ddl-auto=validate` against the migrated MariaDB target: PASS.
- Canonical repository integration suite on a separate disposable MariaDB:
  PASS (15 invocations, including ten concurrent refresh repetitions).
- Backend regression: PASS; 260/260 when the MariaDB integration profile is
  included.
- Canonical schema contract and mapping tests: PASS as part of regression.
- `git diff --check`: PASS.

## Security findings

- Backend `.env` is ignored and was not added to version control. Reports and
  migration output contain no credentials.
- `backend/ai-worker/.env` is currently tracked and has nonempty callback/login
  values. Treat this as a repository hygiene blocker: replace real values with
  placeholders and remove the file from tracking in a separately reviewed
  security change without deleting the developer's local configuration.
- The configured Atlas credential has previously appeared in local diagnostic
  output. Credential rotation and coordinated connection updates are a required
  prerequisite; this task did not rotate it without administrator authority.

## Decisions still required

1. Assign or explicitly retire `store-004`.
2. Provide an owner-approved `user_store` assignment list or formally accept an
   empty assignment table and restricted staff access.
3. Confirm that `Item_Code` is archival only; current evidence rejects both SKU
   replacement and Barcode mapping.
4. Approve keeping Mongo history with missing current SQL parents and the
   nullable-current-resource display behavior.
5. Locate/restore the ten missing historical MinIO objects or approve their
   permanent unavailable-media status; classify the five original orphan
   objects.
6. Rotate Atlas and any tracked worker credentials before a real rehearsal.

## Go/No-Go

**NO-GO for cutover.** The implementation is safe and repeatable for resolved
records, but unresolved ownership, assignments, historical media, and credential
prerequisites are material. After owner decisions, P0-006B should apply an
approved exception manifest, rerun the full disposable rehearsal from a fresh
backup twice, and obtain sign-off before any cutover window is planned.
