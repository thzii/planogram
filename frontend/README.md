# RetailVision frontend

React 19, TypeScript and Vite, styled with Tailwind and shared CSS design tokens.

## Local development

Use Node 24 and npm:

```sh
npm ci
npm run dev
```

Vite serves `http://127.0.0.1:5173` and proxies `/api` to the Spring Boot backend
on port 8080. Set `API_PROXY_TARGET` to override the backend address. The project's
Docker Compose frontend service already configures this for container networking.
See [the Mac runbook](../backend/planogram-backend/RUN-MAC.local.md) for the complete local system.

## Structure

```text
src/
  app/                 Route definitions and provider composition
  layouts/             Public, auth, workspace and empty/error page layouts
  config/              Navigation metadata and role visibility
  pages/               Route-level state and orchestration
  features/
    products/          Catalog, editor/image hooks, registration view and styles
    planograms/        Editor model/hook/view, layout cards, lifecycle and styles
    inspections/       Result loading/polling, snapshot presentation and views
    users/             User form, store assignments and assignment hook
    overview/          Inspection and compliance charts
    stores/            Store form, detail panels, conversion and validation
    home/              Original shelf animation, interactive illustration and media controls
  components/
    ui/                Button, Field, Alert, Modal, PageHeader, StatCard,
                       EmptyState and Skeleton
    feedback/          Global toast, async confirmation and text-input dialogs
    brand/             Shared mark and accessible HTML wordmark
  styles/              Tokens, base controls, components, layouts and motion
  api/                 Typed backend clients and error translation
  auth/                Session lifecycle and identity context
```

Keep route pages responsible for binding URL state and composing feature views;
feature hooks own API work and asynchronous state.
Put reusable UI without business rules in `components/ui`; put domain-specific
presentation and logic inside its feature. Public pages compose `PublicLayout`; account pages use `AuthLayout`. Protected
pages render inside `AppLayout` once, without embedding their own navigation.
`RouteEffects` restores page position and scrolls to section anchors on navigation.

## Design and feedback

`src/styles/tokens.css` is the color source; Tailwind reads the same RGB variables
so opacity utilities work. The visual direction pairs warm paper surfaces, forest ink and restrained lime accents. Red, amber and green
retain their error, warning and success meanings. Reuse `PageHeader`, `StatCard`,
`Button` variants and `Field` instead of duplicating control styles.

`Field` connects its label, hint and validation message through stable IDs.
`Button` keeps native form behavior: pass `type="button"` for non-submit actions,
and `loading` for pending actions. Keep submit handlers guarded against repeats.

Use `useFeedback().notify(message, tone)` for completed actions and nonblocking
feedback. Errors requiring action stay visible using `Alert`; errors inside a
modal must be rendered inside that modal. Error toasts remain until dismissed.

Use `await confirm(options)` or `await prompt(options)` from `useFeedback` for
confirmation and text input. Cancel returns `false` or `null`, respectively.
Permanent product deletion requires an exact SKU (or product ID if no SKU exists).
Navigation cancels pending dialogs. The shared modal traps keyboard focus,
supports Escape, restores focus and locks background scrolling. Use `busy` to
prevent dismissal while a modal's request is in progress.

## Checks

```sh
npm run build
npx playwright install --with-deps chromium webkit
npm run test:ui
```

UI tests run desktop and mobile Chromium against mocked API responses. Shelf
review tests also run on WebKit to cover Safari image processing. Tests cover
catalog search, filters, empty states, role navigation, focus handling, canceled
mutations and typed deletion confirmation. They do not require a running backend
and never change persistent demo data. Failure traces and screenshots are written
to the ignored `test-results/` directory.

## Typography and motion

Manrope Variable and Instrument Serif are self-hosted with Fontsource; no external
font request is needed. Body text and controls use Manrope. Instrument Serif is
reserved for editorial accents and selected display details.

Home retains the original page's open composition with the shared green brand: the shelf-building
animation sits above-left of the main isometric shelves. The full images stay
aligned with the pointer reveal, with copy and a green action in the lower
corners. On mobile the same diagonal scene precedes the copy and action.
`ShelfMotion` uses `assets/1.mp4`, the clean master of the same eight-second
animation. It has no baked checkerboard and needs no white-point or brightness
filter. The media are displayed slightly smaller to preserve detail. Playback
is automatic with no visible or native controls; it pauses outside the viewport.
Reduced motion and media errors use a still from the same clean master.
`RevealLayer` listens only on its own stage,
uses local pointer coordinates and cancels animation frames on leave/unmount.
`ShelfExplorer` also provides a button so touch and keyboard users can reveal
the entire illustration. Illustrative labels are distinct from live results.

The full route review captures public pages, account forms, catalog, planogram
creation/editing, inspection upload, processing, results, history and account
settings. Form tests cover account registration, recovery and password visibility.
Screenshots use CSS pixels so mobile artifacts remain easy to inspect.

## Lists, navigation and languages

Management lists (products, planograms, stores, users, organizations and
registration requests) use server pagination. The shared controls offer 10, 20
or 50 items per page, search, sorting and status filters. Page and filter values
stay in the URL; changing a filter resets the page. Inspection history uses the
same pagination controls with its existing server API. Counts describe the
filtered result, not just the visible rows. Collection-wide statistics were
removed where they depended on loading the entire collection.

Detail and editor pages share a back link. Links from a list remember that
list's page and filters, including the detail → edit → detail sequence. Direct
URLs fall back to the relevant list. Primary navigation pages do not show an
extra back action.

The header language selector supports English and Vietnamese. The preference
persists in `retailvision.language`, updates the document language and formats
dates and numbers using the selected locale. API requests send `Accept-Language`;
backend errors and validation messages return the corresponding
`Content-Language`, while error codes remain stable. Toasts, dialogs, field
validation and network/session errors use the same preference. Product names,
SKUs and other user-entered content retain their original values. Unknown
technical worker failures use a translated fallback in Vietnamese; diagnostic
logs retain their original details.

Management endpoints use `GET /api/{collection}/page`, including the two
`/api/system` collections. Query parameters are zero-based `page`, `size`
(1–100 at the API), `search`, `status`, `sort` (`newest`, `oldest`, `name`,
`name-desc`) and optional `storeId` for planograms. Responses contain `content`,
`page`, `size`, `totalElements`, `totalPages`, `first` and `last`. Tenant and
store-assignment restrictions are applied before counting and paging. Existing
unpaged endpoints remain available for form lookups.

## Brand asset

The generated transparent mark is `public/brand/logo.png`, shared by the header,
sidebar, footer and favicon. `src/config/branding.ts` sets its URL; the RetailVision
wordmark remains HTML (`logoIncludesName: false`) for clear small-size text and
accessibility. `BrandMark` retains a native SVG fallback if the image cannot load.
The generation prompt and review evidence are recorded in [FINAL_REVIEW.md](../docs/FINAL_REVIEW.md).

## Styling convention

Keep Tailwind 3 for layout, spacing, responsive variants and simple local states.
Use CSS for shared tokens, reusable component surfaces, feature-specific visuals,
animations and complex selectors. Both use the same `tokens.css` variables.
Feature styles stay beside their feature; ordered entry imports preserve the
existing cascade. Avoid defining the same property in both utility classes and
unlayered CSS for the same element, and use component variants for repeated
control designs. Keep the current version while cleaning source; a Tailwind major
upgrade is a separate migration.

This follows [Tailwind 3 custom-style guidance](https://v3.tailwindcss.com/docs/adding-custom-styles).

The shared shelf video fades only at its outer edges, on both the homepage and
account pages. The center stays at full opacity without a wash over the shelf.
