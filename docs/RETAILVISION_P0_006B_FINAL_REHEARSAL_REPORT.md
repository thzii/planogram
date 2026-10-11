# RetailVision P0-006B final disposable rehearsal

Run date: 2026-10-10

## Outcome

P0-006B completed the exception audit and a fresh disposable rehearsal. No new
owner approval or authoritative archive was supplied, so no exception was
marked `APPROVED_EXCEPTION`. The final recommendation remains **NO-GO**.

The canonical schema and source MariaDB, MongoDB, and MinIO were not changed.
All write-capable operations targeted read-only-derived disposable copies.

## Exception manifest

The machine-readable manifest is
`docs/RETAILVISION_P0_006B_EXCEPTION_MANIFEST.csv`. It records ResourceType,
ResourceID, source, evidence, resolution, required approval, status, and impact.

Status summary:

- `RESOLVED`: Item_Code archival-only mapping, two raw refresh-token revocations,
  and Mongo UNKNOWN/null Product sentinel classifications.
- `APPROVED_EXCEPTION`: zero; no approval evidence was provided.
- `NEEDS_DECISION`: `store-004`, staff assignments, historical relational
  orphans, and five original MinIO orphan objects.
- `BLOCKED`: missing/ownerless/external media and credential-rotation gates.

## Relational reconciliation

Additional source/code searches found no owner evidence for `store-004` and no
legacy staff-to-Store assignment source. Organization membership was not used as
assignment evidence. `Item_Code` occurs only in legacy/compatibility contracts;
29 values are nonblank and distinct, zero are barcode-shaped, and only one
equals its Product's SKU. The canonical mapping therefore continues to use only
legacy `SKU_Code`, leaving Barcode null and retaining Item_Code in the source
archive.

Fresh run 1 migrated 6 Organizations, 12 Users, 11 Stores, 14 Brands, 11
Categories, 31 Products, 14 ProductImages, 7 Planograms, and 25 blocks.
`store-004` remained quarantined; user_store and user_session remained empty.
Run 2 inserted zero rows in every table. Verification outputs and row-set
checksums were identical. All uniqueness, FK, date, and tenant ownership checks
were zero-violation with foreign-key checking enabled.

## Mongo historical reconciliation

The disposable restore preserved all 48 AnalysisSessions, 12 PlanogramConfigs,
one audit log, and one annotation.

The earlier raw count of 402 missing Product references is refined as follows:

| AnalysisSession detected Product classification | Occurrences | Distinct IDs |
|---|---:|---:|
| Literal `UNKNOWN` sentinel | 398 | 1 |
| Null/missing ProductID sentinel | 7 | 1 sentinel class |
| Resolved real Product | 3 | 1 |
| Missing real-looking Product | 4 | 2 (`product-id-001`, `product-id-002`) |

Thus 405/412 occurrences are UNKNOWN/null sentinel detections, not missing SQL
Products. They must be displayed from Mongo detection data and never joined to
or synthesized as Product rows.

All 35 PlanogramConfig allowed-product occurrences remain real-looking missing
references across 11 distinct IDs. All 12 PlanogramConfig PlanogramIDs are
missing across 12 distinct IDs. AnalysisSession additionally contains one
missing Organization occurrence, five missing Store occurrences across two IDs,
36 sessions without StoreID, and five missing Planogram occurrences across two
IDs. No ownership conflicts were found.

Historical display must use the immutable Mongo snapshot first. A live SQL
lookup is optional enrichment: expose nullable current-resource metadata and an
explicit `unavailable/deleted` state when absent. Active relational operations
must continue to require valid SQL ownership and must never consume orphan IDs.

## MinIO reconciliation

The media inventory was rerun against a fresh volume clone:

- Run 1: 58 unique objects copied, 78 references checksum-verified and updated,
  including all 4 Product thumbnails and 14 product-reference images.
- Run 2: zero copies and zero updates; 83 references were already private.
- Ten missing historical references were checked by exact key,
  case-insensitive key, and same-basename lookup. Every search returned zero
  candidates, so they are not recoverable from the current MinIO volume.
- Two URLs remain ownerless because their document uses missing `org-id-001`.
- The external URL points outside MinIO, was unavailable on read-only recheck,
  and has no authoritative tenant-owned object evidence.
- Five original orphan objects remain retained and unmodified.

Missing, ownerless, and external media were not counted as successful migration.
No ObjectKey was invented, no source object was deleted, and no bucket policy
was changed. History should show a stable "media unavailable" state only after
data-owner approval.

## Security gate

Security status is **FAIL**:

- `be/ai-worker/.env` remains tracked and appears in three commits.
- Its current callback/login values match the only versions found in Git
  history; rotation is not demonstrated.
- No tracked Atlas URI was found, but administrator evidence of Atlas credential
  rotation is absent after prior local diagnostic exposure.
- This task did not print, change, commit, or rotate credentials.

Credential administrators must rotate the Atlas, worker callback, and worker
login credentials, update deployments atomically, replace tracked `.env`
contents with placeholders, and remove the real file from version tracking.

## Verification

- Fresh source clone and canonical 13-table import: PASS.
- Preflight: PASS; all 11 blocking checks returned zero.
- Relational migration run 1: PASS for accepted records.
- Relational migration run 2: PASS; zero inserts and identical checksums.
- MinIO copy/idempotence: PASS for 78 eligible references; unresolved media
  remains explicitly PARTIAL.
- Mongo preservation: PASS, 48/12/1/1 documents retained on the copy.
- Hibernate `ddl-auto=validate` against migrated target: PASS.
- Full backend suite with MariaDB integration enabled: 260/260 PASS.
- `git diff --check`: PASS.

## Go/No-Go

**NO-GO**. Blocking reasons:

1. `store-004` has no approved owner/disposition.
2. No approved staff assignment manifest exists.
3. Missing SQL parents in historical Mongo data lack approval for the proposed
   snapshot fallback behavior.
4. Ten missing, two ownerless, and one external historical media references are
   neither recovered nor approved as retained exceptions.
5. Five orphan MinIO objects lack classification/retention approval.
6. Atlas and worker credential rotation is not confirmed, and a real worker
   `.env` remains in Git history/tracking.

## Next task

P0-006C should be an approval/security gate, not another unchanged migration
run: obtain a signed exception manifest, provide any authoritative Store/staff/
media archive, rotate credentials and clean tracked secret files, then execute
one final rehearsal using the approved manifest. Only that result can support a
cutover change request and rollback-window plan.
