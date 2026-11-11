> Historical record: describes an earlier implementation stage. Status, test counts
> and feature availability are not verification of the current source. See
> [the refactoring record](../REFACTORING_PLAN.md) for current checks.

# RetailVision SW-003 Manual Browser Checklist

Status: **NOT RUN** (no browser runtime was available on 2026-10-11).

Use the canonical local environment and the seeded development accounts. Do
not reset databases or persistent volumes before this check.

## Routing and authentication

1. Open `/does-not-exist` and verify the RetailVision 404 page is shown.
2. Open `/signup` and `/forgot-password`; both must explain that the feature is
   unavailable and must not show a working form or a success message.
3. Submit invalid credentials on `/login`; verify an inline error is shown,
   entered values are retained, and repeated clicks do not create duplicate
   submissions or notifications.
4. Stop the backend temporarily and retry login; verify the UI reports a
   network/service-unavailable error rather than a successful login.
5. With an expired session, open a protected route and verify the normal token
   refresh/login behavior occurs without exposing a raw backend error.

## Role-aware navigation

1. As `ADMIN`, verify Overview, Analyze, Products, Stores, Planograms, and
   History are visible and their existing operations remain available.
2. As assigned `FIELD_AGENT` or `SALES_MANAGER`, verify Analyze, Products,
   Planograms, and History are visible; Stores and Product mutation controls
   are not visible. Planogram create/edit navigation must match the backend
   operational-role policy.
3. As `SYSTEM_ADMIN` or `TRIAL_USER`, verify operational navigation is hidden.
   Directly opening an operational URL must show access denied or redirect via
   the protected-route behavior; it must not render protected data.

## Business errors and form preservation

1. Create a Store with a duplicate Store Code; expect HTTP 409 and the specific
   business message. Verify the form values remain available for correction.
2. Submit invalid Store fields; expect HTTP 400 and clear validation feedback.
3. Create or update a Product with a duplicate SKU in the same Organization;
   expect HTTP 409 and retained Product form values.
4. Try selecting an inactive Product image as thumbnail; expect a conflict
   message and no false success state.
5. Create a duplicate Planogram Code, duplicate row/order block, or invalid
   layout; expect a safe 400/409 message and no partial-success message.
6. Open a missing Product, Store, or Planogram ID; expect a safe not-found
   state. Verify no stack trace, SQL detail, secret, or internal class name is
   displayed for any 500 response.

## Completion evidence

Record the tested role/account type, browser/version, date, relevant response
status/code, and screenshots for failures. Do not record passwords, access
tokens, refresh cookies, or other credentials.
