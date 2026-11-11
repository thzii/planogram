# RetailVision runtime authorization

Reviewed against source: 2026-11-11. This describes implemented behavior;
[FINAL_REVIEW.md](FINAL_REVIEW.md) records executed runtime checks.

## Identity and scope

- `JwtAuthFilter` verifies the access token against the active user's current
  username, role and organization. Tenant scope comes from that verified JWT.
  `X-Tenant-ID` and `OrgID` query parameters do not select another organization.
- `SYSTEM_ADMIN` has no implicit tenant and can use explicitly global endpoints.
- `ADMIN` has organization-wide access. Store-derived resources for
  `SALES_MANAGER` and `FIELD_AGENT` require active store assignments.
- Supported user roles are SYSTEM_ADMIN, ADMIN, SALES_MANAGER and FIELD_AGENT.
- Worker authentication is a separate service identity: `X-AI-Worker-Secret`
  plus job-scoped `X-Organization-Id`, validated by `AiCallbackAuthFilter`.
  Worker calls do **not** require a tenant-user JWT.

## Endpoint permissions

| Resource | Allowed identities | Scope / details |
| --- | --- | --- |
| Login, refresh, logout, forgot/reset password | Public credential/session flow | Refresh/reset tokens are not ordinary access JWTs; reset revokes existing sessions |
| `POST /api/organization-registrations` | Public | Creates a pending request; approval is separately restricted |
| `/api/auth/me`, profile, change password | Authenticated user | Own identity only |
| `/api/system/**` | SYSTEM_ADMIN | Organization administration and registration approval/rejection |
| `/api/users/**`, including store assignments | ADMIN | Own organization; cannot create SYSTEM_ADMIN |
| `GET /api/stores/all` | SYSTEM_ADMIN | Explicit global read |
| Store list/page/detail | ADMIN, SALES_MANAGER, FIELD_AGENT | Organization-wide ADMIN; active assigned stores for staff |
| Store create/update | ADMIN | Own organization; active state managed by update |
| Store deletion | No controller endpoint | No destructive store-delete API is implemented |
| Brand/category reads | SYSTEM_ADMIN, ADMIN, SALES_MANAGER, FIELD_AGENT | Global catalog |
| Brand/category writes | SYSTEM_ADMIN | Global catalog |
| Product reads and image/embedding metadata | ADMIN, SALES_MANAGER, FIELD_AGENT | Organization ownership through Product |
| Product/image/embedding writes | ADMIN | Scoped parent lookup; product deletion can conflict with existing references |
| Planogram reads/page | ADMIN, SALES_MANAGER, FIELD_AGENT | Planogram → Store ownership and assignments |
| Planogram create/update | ADMIN, SALES_MANAGER | Accessible stores; FIELD_AGENT is inspection-only |
| Planogram duplicate/status transition | ADMIN | Accessible store plus lifecycle validation |
| Inspection creation/status/history; dashboard | ADMIN, SALES_MANAGER, FIELD_AGENT | Organization and accessible stores; snapshot/history semantics preserved |
| Media upload | ADMIN, SALES_MANAGER, FIELD_AGENT | ADMIN: product/inspection; staff: inspection images |
| Managed media read | Authenticated tenant user or worker | Organization in path must match identity/job scope; not gated by store assignment or operational role |
| `/api/ai/**`, inspection callback | Worker identity | Shared secret plus explicit organization; user roles alone do not authorize calls |
| Legacy subcategory/competitor APIs | Existing per-route role gates | Compatibility handlers return 410 after authorization; no canonical relational persistence |

List endpoints apply ownership/assignment constraints before paging and counting.
An inaccessible resource may produce 403 or a scoped 404 depending on its module;
no cross-organization data should be returned.

## Known implementation limits

Organization active status is checked by the login/refresh flow. Existing JWT
requests currently revalidate the active user and matching role/organization
claims, but `JwtAuthFilter` does not re-query organization status per request.
Suspending an organization therefore is not documented as immediate revocation
of every previously issued access JWT. This is a separate hardening task.

CSRF is disabled in the current security configuration. Refresh cookies use the
configured Secure/SameSite behavior; the default local configuration is HTTP
with SameSite=Lax. Email delivery depends on actual SMTP configuration and was
not exercised in this review.

## Source and regression evidence

Primary source: `SecurityConfig`, `JwtAuthFilter`, `AiCallbackAuthFilter`,
`StoreAccessService`, module controller annotations and service ownership checks.
The retired header/query-based `TenantInterceptor` and its empty commented
configuration were removed; tenant establishment is owned by the security filters.

Regression includes the security HTTP suites, pagination scope tests,
organization/user tests, media/worker callback tests, and isolated MariaDB tests.
Live smoke also verifies anonymous 401, tenant ADMIN 403 on system APIs, and that
spoofed tenant headers/query parameters do not change the product response.
