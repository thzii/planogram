# RetailVision documentation

Start with the [repository README](../README.md), then the guide for your setup.
Current implementation and verification are separated from historical records.

## Current reference

- [Planogram compliance design](PLANOGRAM_COMPLIANCE_DESIGN.md) — v4 scoring, evidence, policies, verdicts and acceptance cases; identifies implemented behavior and future extensions.
- [Final review](FINAL_REVIEW.md) — current source assessment and executed checks.
- [Architecture](ARCHITECTURE.md) — module boundaries, feature ownership and styling rules.
- [Testing](TESTING.md) — repeatable commands and regression scenarios.
- [Authorization](RETAILVISION_AUTHORIZATION_MATRIX.md) — implemented roles, data scope and limits.
- [Database](../backend/planogram-backend/database/README.md) — schema, manual migrations and optional seeds.
- [Cleanup inventory](CLEANUP_INVENTORY.md) — current cleanup decisions and recovery location.
- [Application E2E scenarios](APP_E2E_TEST_CASES.md) — manual scenarios, not a PASS report.
- [Refactoring record](REFACTORING_PLAN.md) — latest structural changes and archived verification context.

## Development

- [Mac / Docker setup](development/macos.md)
- [Mac daily runbook](../backend/planogram-backend/RUN-MAC.local.md)
- [Windows / PowerShell](development/windows.md)
- [Frontend](../frontend/README.md)
- [AI worker](../backend/ai-worker/README.md)

## Historical evidence

Earlier roadmap/audit, baseline, manual SW checklists and demo reports live in
[archive](archive/README.md). Their counts/status apply to the recorded source
version and should not be read as verification of the current working tree.

[Legacy migration evidence](migration/README.md) remains maintained separately
while cutover is deferred. It is not an instruction to run migration SQL against
the current development database.
