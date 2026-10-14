# RetailVision Runtime Authorization Matrix

Updated: 2026-10-10 — P0-DB-VERIFY

## Policy

- An organization-scoped JWT is accepted only when its username, role, and
  `OrgID` still match the active database user. Request headers, query strings,
  and bodies cannot select a tenant.
- `SYSTEM_ADMIN` has nullable `OrgID`. It may use explicitly global endpoints,
  but it does not receive an implicit organization or bypass tenant ownership.
- `ADMIN` has organization-wide access to tenant resources. `FIELD_AGENT` and
  `SALES_MANAGER` are additionally restricted by active `user_store`
  assignments for Store-derived resources. `TRIAL_USER` has no runtime resource
  access until a product policy is approved.
- Cross-organization resource identifiers are resolved through scoped queries
  or parent ownership. Invalid/stale JWT tenant or role claims return 401.

## Endpoint matrix

| Resource / endpoint | SYSTEM_ADMIN | ADMIN | SALES_MANAGER | FIELD_AGENT | TRIAL_USER | Ownership enforcement |
|---|---|---|---|---|---|---|
| Authentication login/refresh/logout and password recovery | Public credential/session flow | Same | Same | Same | Same | Reset responses do not disclose account existence; only a SHA-256 token hash is stored, links expire and are single-use, and successful reset revokes all sessions |
| `GET /api/auth/me` | Own identity, nullable OrgID | Own identity | Own identity | Own identity | Own identity | JWT user/role/OrgID bound to current database row |
| `/api/users/**` | Denied | CRUD within own organization | Denied | Denied | Denied | Scoped repository lookup; organization ADMIN cannot create SYSTEM_ADMIN |
| `GET /api/stores/all` | Global read | Denied | Denied | Denied | Denied | Explicit global route |
| `POST/PUT /api/stores/**` | Denied | Own organization | Denied | Denied | Denied | Organization derives from authenticated ADMIN; no request-selected OrgID |
| `GET /api/stores[/id]` | Denied | Own active organization Stores | Assigned active Stores | Assigned active Stores | Denied | `StoreAccessService`, Store.OrgID, active `user_store` |
| `GET /api/brands/**`, `/api/categories/**` | Allowed | Allowed | Allowed | Allowed | Denied | Global data; no OrgID |
| Global Brand/Category mutations | Allowed | Denied | Denied | Denied | Denied | SYSTEM_ADMIN only |
| Legacy SubCategory / competitor routes | Role-gated, then 410 | Role-gated, then 410 | Read legacy route only | Read legacy route only | Denied | No relational persistence remains |
| `GET /api/products/**` including image metadata | Denied | Own organization | Own organization | Own organization | Denied | Product.OrgID; image/embedding owner derives through Product |
| Product/image/embedding mutations | Denied | Own organization | Denied | Denied | Denied | Scoped ProductID/ImageID/EmbeddingID parent lookup |
| `GET /api/planograms[/id]` | Denied | Own organization Stores | Assigned Stores | Assigned Stores | Denied | Planogram → Store.OrgID and `StoreAccessService` |
| `POST/PUT /api/planograms/**` | Denied | Own organization Stores | Assigned Stores | Denied | Denied | Products must match Store organization; FIELD_AGENT is inspection-only |
| `POST /api/inspections/analyze` | Denied | Own organization Stores | Assigned Stores | Assigned Stores | Denied | Store assignment, Planogram/Store match, managed media ownership |
| `GET /api/inspections/{sessionId}` | Denied | Own organization Stores | Assigned Stores | Assigned Stores | Denied | Mongo `context.orgId`, Store, and Planogram are revalidated |
| `POST /api/media/upload` | Denied | Product and inspection images | Inspection images | Inspection images | Denied | Object key derives from authenticated organization |
| `GET /api/media/files/{org}/{folder}/{id}` | No implicit tenant | Own organization | Own organization | Own organization | Denied | Path OrgID checked before MinIO access |
| `/api/ai/**` and inspection callback | Worker trust only | Denied without worker secret | Denied | Denied | Denied | Organization JWT plus worker secret; request-local worker authority |

## Non-controller resources

- `UserStoreService` has no public controller and validates User, Store, and the
  assigning user against one authenticated organization.
- `PlanogramProduct` has no direct endpoint. Access follows its authorized
  Planogram; Product assignment is organization-scoped.
- Browser embedding APIs expose metadata, not `EmbeddingData`; vectors are
  returned only through the worker candidate endpoint.
- Organization management and registration controllers do not yet exist.
- Logout revokes the current refresh session only. The stateless access JWT is
  not immediately revoked and remains valid until its configured expiry; the
  normal JWT filter still rejects it earlier if user active state, role, or
  OrgID no longer matches the database.
- The refresh cookie is HttpOnly, scoped to `/api/auth`, defaults to SameSite=Lax,
  and exposes environment-specific `AUTH_REFRESH_COOKIE_SECURE` and
  `AUTH_REFRESH_COOKIE_SAME_SITE` settings. Production HTTPS must set Secure.

## Response policy

- `401`: missing/invalid token, stale or mismatched role/OrgID claim, or missing
  tenant context.
- `403`: authenticated role lacks permission or assigned Store access.
- `404`: a resource/parent ID is absent from the authenticated ownership scope.

## Known blockers and deferred risks

- Store creation/update now follow the canonical tenant model: organization
  ADMIN mutates only its authenticated organization. SYSTEM_ADMIN retains the
  explicit global read route but receives no implicit tenant and cannot mutate.
- Legacy external media URLs cannot be ownership-validated like managed
  `/api/media/files/...` URLs. New managed media is tenant-safe.
- CSRF is globally disabled. SameSite=Lax and POST-only refresh/logout mitigate
  common cross-site form requests, but there is no Origin/Referer validation or
  CSRF token. This remains a security hardening item, and SameSite must not be
  relaxed to None without adding an explicit CSRF defense.
- TRIAL_USER policy is not approved, so it remains denied from runtime resource
  endpoints rather than receiving implicit access.
