> Historical record: describes an earlier implementation stage. Status, test counts
> and feature availability are not verification of the current source. See
> [the refactoring record](../REFACTORING_PLAN.md) for current checks.

# RetailVision SW-004 Manual Browser Checklist

Status: **NOT RUN** (the computer-use runtime exposed no browser on 2026-10-12).

1. Sign in as the seeded ADMIN and open `/planograms`.
2. Verify Store, status, and Code/Name filters work together.
3. Create a Planogram and verify it starts as DRAFT; the Builder must not allow
   an arbitrary status change.
4. Add repeated SKU blocks on multiple shelves, save, reload, and preview.
5. Duplicate it with a unique Code/Name. Verify the copy is DRAFT, opens in the
   existing Builder, preserves row/order/quantity/repeated SKU blocks, and has
   no Inspection history copied from the source.
6. Try the same duplicate Code and verify a conflict appears without success.
7. Activate a valid non-empty DRAFT and verify it appears in Analyze.
8. Try activating an empty layout or one containing an inactive Product; verify
   rejection and that status remains unchanged.
9. Deactivate the ACTIVE Planogram and verify it disappears from Analyze while
   its detail and historical Inspections remain accessible.
10. Verify only DRAFT/INACTIVE Planograms expose Builder edit navigation.
11. Verify FIELD_AGENT/SALES_MANAGER retain Store-scoped reads and Builder
    access but do not see ADMIN-only duplicate/status controls.
12. Verify another Organization cannot filter, duplicate, transition, or open
    the Planogram.

Do not record passwords, tokens, cookies, or other credentials in evidence.
