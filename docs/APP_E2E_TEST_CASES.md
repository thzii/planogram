# RetailVision end-to-end test checklist

This document describes scenarios to execute, not a PASS report. See
[FINAL_REVIEW.md](FINAL_REVIEW.md) for executed checks. Email scenarios require
configured SMTP. Organization suspension blocks login/refresh; current JWT
requests do not revalidate organization status on every request (see the
[authorization matrix](RETAILVISION_AUTHORIZATION_MATRIX.md)). Record that gap
separately when executing SYS-14 rather than claiming it is already enforced.

## Test data and accounts

Prepare two organizations (`ORG_A`, `ORG_B`) and these accounts:

| Account | Organization | Role |
|---|---|---|
| `system.admin` | none | `SYSTEM_ADMIN` |
| `orga.admin` | ORG_A | `ADMIN` |
| `orga.sales` | ORG_A | `SALES_MANAGER` |
| `orga.agent` | ORG_A | `FIELD_AGENT` |
| `orgb.admin` | ORG_B | `ADMIN` |

ORG_A should have two active stores and one inactive store. Assign Store A1 to the field agent and sales manager; leave Store A2 unassigned. ORG_B must have separate stores, products, planograms and inspections.

## 1. Public pages and authentication

| ID | Test | Expected result |
|---|---|---|
| AUTH-01 | Open `/`, `/login`, `/forgot-password`, `/signup` without signing in | Pages load without authentication |
| AUTH-02 | Open `/overview`, `/system`, `/admin/users` anonymously | Redirected to login |
| AUTH-03 | Login with each valid role | Redirected to that role's home page |
| AUTH-04 | Login with a wrong password | Generic authentication error; no account details leaked |
| AUTH-05 | Login with an unknown username | Same generic error as wrong password |
| AUTH-06 | Deactivate a user and try to login | Login is denied |
| AUTH-07 | Suspend the user's organization and try to login | Login is denied for tenant users |
| AUTH-08 | Refresh the browser on a protected page | Session remains valid and page reloads |
| AUTH-09 | Sign out, then use browser Back | Protected data is not accessible |
| AUTH-10 | Let the access token expire while refresh token is valid | Request refreshes once and continues |
| AUTH-11 | Revoke/expire refresh session | User is returned to login |

## 2. Organization registration and SYSTEM_ADMIN

| ID | Test | Expected result |
|---|---|---|
| SYS-01 | Submit `/signup` with valid organization/contact information | Request created as `PENDING`; success screen shown |
| SYS-02 | Submit missing/invalid name, email or oversized values | Validation error; no row created |
| SYS-03 | Submit another pending request using the same email | Conflict returned; duplicate is not created |
| SYS-04 | Login as SYSTEM_ADMIN | Only System navigation and profile are shown; tenant Overview is hidden |
| SYS-05 | Open `/system` | Organization metrics, list and registration requests load |
| SYS-06 | Approve a pending request | Organization becomes active; one ADMIN user is created; request becomes `APPROVED` |
| SYS-07 | Check approved contact mailbox | One-time password setup/reset email is received |
| SYS-08 | Use setup link and login as the new administrator | Password is accepted and organization workspace opens |
| SYS-09 | Approve the same request again | `409 Conflict`; no duplicate organization/user |
| SYS-10 | Reject a pending request with a reason | Status becomes `REJECTED`; reason remains visible |
| SYS-11 | Create an organization directly in System Console | Organization and first ADMIN are created; invite email sent |
| SYS-12 | Create organization with duplicate name or admin email | Conflict; transaction creates neither organization nor user |
| SYS-13 | Change plan `TRIAL ↔ PREMIUM` | Change persists after refresh |
| SYS-14 | Set organization to `SUSPENDED` | Existing tenant sessions/next authenticated requests are rejected according to auth policy |
| SYS-15 | Restore organization to `ACTIVE` | Tenant users can authenticate again |
| SYS-16 | Call `/api/system/**` anonymously or as tenant ADMIN | `401` when anonymous, `403` for tenant role |
| SYS-17 | SYSTEM_ADMIN attempts tenant operational routes | Access denied; no tenant impersonation |

## 3. Profile, password and recovery

| ID | Test | Expected result |
|---|---|---|
| ACC-01 | Open avatar menu | Name, email, role, profile link and sign out are shown |
| ACC-02 | Update full name, email and phone with valid values | Saved and visible after refresh |
| ACC-03 | Change profile email to an email already used by another user | Conflict; original data remains |
| ACC-04 | Change password with incorrect current password | Rejected |
| ACC-05 | Change password to the current password | Rejected |
| ACC-06 | Change password successfully | Other sessions are revoked; new password works |
| ACC-07 | Request reset for an existing active email | Generic `202`; email arrives with one-time link |
| ACC-08 | Request reset for a nonexistent/inactive email | Same generic response; no enumeration leak |
| ACC-09 | Request reset twice within one minute | Throttled internally; no email flood |
| ACC-10 | Use a reset link once | Password changes and existing sessions are revoked |
| ACC-11 | Reuse, alter or wait for expiry of reset token | Rejected as invalid/expired |

## 4. Organization ADMIN: users and stores

| ID | Test | Expected result |
|---|---|---|
| ADM-01 | ADMIN opens Users | Only users in the current organization appear |
| ADM-02 | Create ADMIN, SALES_MANAGER and FIELD_AGENT | Users are created in current OrgID only |
| ADM-03 | Create duplicate username/email or invalid role | Rejected without partial data |
| ADM-04 | Deactivate/reactivate another user | Status persists and affects login |
| ADM-05 | Assign Store A1 to FIELD_AGENT/SALES_MANAGER | Assignment becomes active and controls accessible data |
| ADM-06 | Remove store assignment | User loses access to that store's operational records |
| ADM-07 | Attempt to assign ORG_B store/user through modified API IDs | `404/403`; no cross-tenant relationship created |
| ADM-08 | ADMIN creates and edits a store | Store remains owned by current OrgID |
| ADM-09 | Duplicate StoreCode inside same organization | Rejected |
| ADM-10 | Same StoreCode in different organizations | Allowed if uniqueness is organization-scoped |
| ADM-11 | Non-ADMIN opens `/stores` or `/admin/users` directly | Route/API access denied |

## 5. Products and global catalog

| ID | Test | Expected result |
|---|---|---|
| CAT-01 | SYSTEM_ADMIN creates/updates Brand and Category through API | Global master record changes successfully |
| CAT-02 | Tenant ADMIN attempts global Brand/Category mutation | `403 Forbidden` |
| CAT-03 | SYSTEM_ADMIN creates/updates/deactivates Competitor Product | Global competitor lifecycle succeeds |
| CAT-04 | Tenant ADMIN assigns/removes a global competitor | Assignment changes only for its organization |
| PROD-01 | ADMIN registers a product with required SKU data and reference image | Product is created for current organization |
| PROD-02 | Register duplicate SKU in same organization | Rejected |
| PROD-03 | Use same SKU in another organization | Allowed and remains isolated |
| PROD-04 | Upload unsupported/oversized/empty file | Clear validation error; no broken product/reference record |
| PROD-05 | Update product setup and reference images | Changes persist and embedding job is dispatched |
| PROD-06 | SALES_MANAGER/FIELD_AGENT views Products | Read allowed; create/setup actions unavailable |
| PROD-07 | Modify product ID/object key to target another OrgID | `403/404`; media is not exposed |

## 6. Planograms

| ID | Test | Expected result |
|---|---|---|
| PLN-01 | ADMIN creates a planogram for an owned store/products | Draft created successfully |
| PLN-02 | SALES_MANAGER creates/edits planogram | Allowed |
| PLN-03 | FIELD_AGENT attempts create/edit | UI action hidden and API returns `403` |
| PLN-04 | View list/detail as operational roles | Only current organization and assigned-store scope is visible |
| PLN-05 | Save invalid shelf dimensions, facings or foreign product/store IDs | Validation error; no partial update |
| PLN-06 | ADMIN duplicates a planogram | New independent draft is created |
| PLN-07 | SALES_MANAGER/FIELD_AGENT attempts duplicate/status administration | `403` |
| PLN-08 | ADMIN changes lifecycle status using valid transition | Status and audit timestamps persist |
| PLN-09 | Attempt invalid lifecycle transition | Rejected and previous state remains |
| PLN-10 | Directly request ORG_B planogram ID | `403/404`; no metadata leaked |

## 7. Inspection, AI processing and results

| ID | Test | Expected result |
|---|---|---|
| AI-01 | Upload a valid shelf image for accessible store/planogram | Inspection session is created and processing page opens |
| AI-02 | Upload without store/planogram or with mismatched ownership | Rejected before job dispatch |
| AI-03 | FIELD_AGENT analyzes assigned Store A1 | Allowed |
| AI-04 | FIELD_AGENT analyzes unassigned Store A2 | Denied |
| AI-05 | Kafka worker receives job and completes callback | Status progresses to completed and results load |
| AI-06 | Stop worker/Kafka and submit | UI shows pending/failed behavior without falsely reporting completion |
| AI-07 | Restart worker/Kafka | Retry/recovery does not duplicate final inspection records |
| AI-08 | Send callback without worker secret | `401/403` |
| AI-09 | Send callback with worker secret but wrong OrgID/session relationship | Rejected |
| AI-10 | Open results | Detected products, compliance metrics and managed media render correctly |
| AI-11 | Directly request another organization's inspection/media URL | `403/404` |
| AI-12 | Run production YOLO checkpoint on a labeled shelf validation set | Per-SKU-box recall >= 90% at IoU 0.5; report precision, recall and missed boxes; merely returning boxes is not a pass |
| AI-13 | Match labeled shelf crops whose SKU has active reference images | Top-1 SKU accuracy >= 95%; each accepted result passes both similarity and top-1/top-2 margin thresholds |
| AI-14 | Match crops of products absent from the organization catalog | At least 90% remain `UNKNOWN`; no foreign or visually similar SKU is silently assigned |
| AI-15 | Run the same labeled set after changing model, preprocessing or thresholds | Results are compared with the previous baseline; regression blocks release and persisted embeddings are regenerated when the embedding contract changes |

## 8. Dashboard and history

| ID | Test | Expected result |
|---|---|---|
| DASH-01 | Open Overview with default date/store filters | Metrics match current organization data |
| DASH-02 | Filter by accessible store and date range | Cards/charts/history update consistently |
| DASH-03 | FIELD_AGENT with one assignment opens dashboard/history | Only assigned-store data appears |
| DASH-04 | Use timezone/date boundary around midnight | Records fall into the correct local day |
| DASH-05 | Organization has no inspections | Empty state appears without errors/NaN |
| DASH-06 | Attempt filter using foreign store ID through API | Rejected or ignored securely |

## 9. Security and tenant isolation

| ID | Test | Expected result |
|---|---|---|
| SEC-01 | Replace route IDs with ORG_B IDs while logged into ORG_A | No ORG_B data is returned |
| SEC-02 | Send expired, malformed or wrongly signed JWT | `401` |
| SEC-03 | Change role/org claims client-side without valid signature | `401`; server never trusts edited claims |
| SEC-04 | Repeat privileged API calls as every lower role | `403` according to role matrix |
| SEC-05 | Submit HTML/script strings in names and view them later | Rendered as text; no script execution |
| SEC-06 | Send oversized payloads and invalid enum values | Controlled `400`; no stack trace/secret in response |
| SEC-07 | Inspect API errors and application logs | No passwords, reset tokens, JWTs or SMTP secrets logged |
| SEC-08 | Concurrently approve/update the same resource | One valid outcome; no duplicates or corrupted state |
| SEC-09 | Verify inactive store/user/assignment behavior | Inactive resources grant no operational access |

## 10. Browser and reliability checks

| ID | Test | Expected result |
|---|---|---|
| UX-01 | Test desktop and mobile navigation for every role | Only authorized links appear; menu closes/navigates correctly |
| UX-02 | Refresh every routed page directly | Vite routing serves the application; no server 404 |
| UX-03 | Double-click submit buttons on forms | Busy state prevents duplicate requests |
| UX-04 | Backend unavailable during request | Friendly error shown; page does not crash |
| UX-05 | Slow network during login/upload/AI processing | Loading state remains understandable and actions are not duplicated |
| UX-06 | Keyboard-only navigation and form errors | Focus, labels and controls remain usable |

Record for every failed case: account/role, OrgID, StoreID, request URL/method, HTTP status, response body, browser console, backend log timestamp and a screenshot.
