# P0-006A legacy migration runbook

These scripts migrate only reviewed legacy data into the unchanged 13-table
canonical schema. They are not an application startup migration and must never
be pointed at the source database.

## Safety boundary

- Restore a logical backup into a disposable schema named
  `retailvision_legacy`.
- Import `database/schema.sql` unchanged into `retailvision_db` on the same
  disposable MariaDB server.
- Clone MongoDB and MinIO before invoking the media migration tool. The tool's
  `--migrate` mode updates URLs, so all SQL, MongoDB, and MinIO endpoints must
  resolve to disposable copies.
- Keep Hibernate at `ddl-auto=validate`. Do not use `create` or `update`.
- Do not expose credentials in commands, logs, or reports. Supply them through
  the process environment and rotate the configured Atlas credential before a
  real rehearsal.

The migration deliberately does not create canonical exception tables. Its
exception report is the versioned preflight output plus the reviewed dry-run
report; unresolved records remain in the untouched source backup.

## Execution order

1. Run `002_legacy_preflight.sql` and archive its output. Every
   `BLOCKING_CHECK` must be zero. Review every exception row.
2. Run the standalone `LegacyMediaMigrationTool --dry-run` against the copies.
3. Run `LegacyMediaMigrationTool --migrate` only on the copies. It performs
   create-only object writes, reads each target back, verifies byte length and
   SHA-256, rechecks the source, and conditionally replaces the old URL.
4. Run `002_legacy_preflight.sql` again. Only checksum-verified managed media
   URLs are eligible for relational migration.
5. Run `002_legacy_to_canonical.sql`. It aborts on source ownership/uniqueness
   problems or conflicting IDs in a partial target, preserves supported IDs,
   and reports inserted/quarantined counts.
6. Run `002_legacy_verify.sql` and archive the counts, integrity checks, and
   checksums.
7. Repeat steps 3, 5, and 6. The second run must copy/insert/update zero records
   and verification checksums must be identical.
8. Run Hibernate validation against the migrated target. Run destructive
   repository integration tests only against another clean disposable
   canonical database, never against the migrated evidence database.

## Intentional exclusions

- A Store is accepted only with exactly one active `organization_store` owner.
- `user_store` remains empty without an approved assignment source.
- `Item_Code` is neither `SKU_Code` nor `Barcode`; canonical SKU comes from
  legacy `SKU_Code`, and Barcode remains null.
- Raw refresh tokens are discarded and no `user_session` rows are synthesized.
- SubCategory, competitor, organization-usage, and other non-canonical tables
  stay only in the source backup.
- Product images enter `product_image` only after the media tool produced a
  verified relative managed URL. ObjectKey is then derived from that verified
  URL; no key is invented from a legacy URL.
- MongoDB documents remain MongoDB documents. Missing SQL parents are reported,
  not fabricated.

## Rollback

Before cutover, rollback means discarding the disposable target and keeping all
source systems untouched. A real cutover requires a separately approved backup,
maintenance window, final delta reconciliation, connection switch, and tested
restore procedure. These scripts do not perform that cutover.
