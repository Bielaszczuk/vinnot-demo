# Web routing, access and state

## Access matrix

| Level | Routes | Guard |
|---|---|---|
| public without shell | login, register, register/success, forgot-password, reset-password, verify-email, unsubscribe, confirm-email-change | none |
| checkout return | payments/return | none; outside AppShell, status from an opaque receipt |
| onboarding | complete-profile | ProtectedRoute + TermsGate, outside AppShell |
| public | home, about, contact, help, legal and legal/:slug, legal/ranking, terms, privacy, cookies, content-policy | none; legal information bypasses incomplete-onboarding redirection |
| service states | 403, 404, 500, 503, 429, offline, timeout, wildcard | none; inside AppShell |
| catalog | wines, detail, events, wineries, routes | AppShell + ProtectedLayout |
| authenticated | compare, scan, AI profile, profile, profile/points, taste-quiz, cellar, community, my-tickets, my-tickets/:id, users/:id, users/:id/followers, users/:id/following, feed | ProtectedLayout |
| partner | partner/events | PartnerLayout (`PARTNER` or `ADMIN`) |
| payment account | partner/payments, partner/payments/callback | no route guard, outside AppShell; exist only with the payments flag |
| administrative | dashboard, wines, wines/:id/ai-profile, wineries, events, routes, reviews, wine-submissions, catalog-suggestions, publications, community | AdminLayout (`ADMIN` or `MODERATOR`) |
| strict admin | users, notifications, social-posts, app-versions | AdminOnlyLayout (`ADMIN`) |

Every page except home and the service-state pages (403, 404, 500, 503, 429,
offline, timeout) uses a lazy import with `PageLoadingFallback`, including the
authentication, ticket and checkout-return pages, so the entry bundle carries
only the shell. Wildcards resolve to NotFound inside the shell.

## Providers and restoration

Auth mounts after router/store/query so it can restore identity, configure
transport handlers, clear cache and navigate. The app renders while the session
restores: public pages show at once, guards show a neutral state rather than
redirecting prematurely, and the header, drawer and home keep their sign-in,
sign-up or account controls out until the restore ends.

## Cache model

```mermaid
flowchart LR
    URL["URL params/search"] --> VM["Page ViewModel"]
    VM --> Q["Query hook + key"]
    Q --> CACHE["TanStack Query cache"]
    CACHE --> SERVICE["Application service"]
    SERVICE --> CLIENT["API client"]
    CLIENT --> HTTP["HTTP transport"]
    MUT["Mutation"] --> INVALIDATE["targeted invalidation"]
    INVALIDATE --> CACHE
```

[View the full “Cache model” diagram](https://images.vinnot.com/docs/diagrams/v1/en/frontend-web-architecture-navigation-and-state-8e3ca861e35c.svg)

Keys include every parameter affecting results. `enabled` prevents invalid-ID
requests. `keepPreviousData` may retain a page during pagination without
presenting it as the response to new filters.

Follow and unfollow (`useFollowUser`) are optimistic: the button, the profile
follower count and every cached list under `social` change at once; a failed
request restores the previous copy and warns. When it settles, profiles, people
lists and the feed are invalidated, but not «People to follow», so a person just
followed keeps showing «Following» until the list loads again. Someone else's
cellar is only requested when the profile says `cellarVisible`; the service turns
a `403 CELLAR_NOT_VISIBLE` into a locked cellar state.

## Refresh and logout

The interceptor does not import Redux. Auth registers token-read, refresh and
failure callbacks. A shared promise prevents duplicate refresh. Logout attempts
backend invalidation and always clears local tokens/cache. Signing out from the header
menu or from the mobile drawer uses the same `useAuth().logout` and then goes to
`/login`. A sign-out the person chooses elsewhere (terms gate «Not now · sign out»,
account deactivation and deletion) records the page it happened on: on that page
`ProtectedRoute` sends them to the public home instead of
`/login?returnUrl=…`, and the record is forgotten once they move to another page.
Deactivation and deletion also end the browser session on the server, so the
refresh cookie of the closed account is not rejected on the next start and sign-in
never shows "Your session has expired" after a sign-out the person chose. They
confirm with a message; closing the identity confirmation a sensitive action asks
for is not an error, shows none and gives focus back to the button that started it.

## Roles and ownership

Guards filter UX, but `403` remains expected. Partner may edit owned events only;
ownership cannot be inferred from the displayed object. Every administrative
route declares the authorities required by its backend endpoint.

## URL as contract

The catalog keeps `q`, `type`, `grape`, `country`, `region` and `page` in the URL
(`useUrlFilters`), so Back, reloads and shared links restore the same results; a
malformed page is the first page. An empty `country=` means "all countries" and
turns the located country off; paging or searching pins the located country in
the URL. A country linked in English or by ISO code (`?country=Bhutan`) filters by
the stored catalog name, and the catalog waits for the country list before its
first request, so it never asks for the unresolved name. Search text stops at 512
characters, the API limit, with a visible note. Country, region and grape options
are labeled in the interface language and ordered by that label with
`Intl.Collator` (`sortByLabel`), so «Bélgica» comes before «Bután» and «Germany»
after «France»; the events and routes filters follow the same rule. The comparison's wine picker asks the catalog only while it is open and once two characters settled, so opening it never fetches the unfiltered list. The blend
shows as «Corte»/«Blend» and the catch-all grape as «Otra»/«Other». The navigation marks only the most
specific section as current (`aria-current`), so `/wines/scan` highlights Scan. See [catalog](../../modules/wines/architecture.md). The paginated staff lists keep their column order as
`sortBy` and `sortDirection` (`useUrlSort`): only the keys a list accepts are read, and changing the order returns
to the first page. The events and routes search boxes keep their own text and write `?search=` 350 ms after the last
keystroke (`useUrlSearchInput`); because the router applies URL changes in a transition, only a URL change that is not
the box's own last write (Back, a shared link, clearing filters) replaces the typed text. Modals and unsent drafts remain local.

## Required states

Every page handles loading, empty, recoverable error, forbidden, not-found and
success. Navigation-cancelled requests do not toast. Validation maps to fields:
400 `INVALID_REQUEST` and 422 carry `details: [{ field, message }]`, shown on the
form field when the form has it. Conflicts request a decision; offline/timeouts
offer safe retry. `apiErrorMessage` translates codes and statuses, including
`INVALID_DATE`, `DATA_INTEGRITY_VIOLATION` and 413 `REQUEST_BODY_TOO_LARGE`.

## Test cases

Cover anonymous redirects, safe post-login return, roles, restored session,
concurrent refresh, logout clearing, back/forward filters, lazy fallback,
403/404 and no request for invalid parameters.

## Scroll and account-access return

`RouteScroll` owns the viewport at the router boundary. A PUSH to another page
starts at the top; a hash waits up to two seconds for its lazy section and uses
`scroll-margin-top` to clear the header. Query-only changes do not reset scroll.
POP restores in-memory positions keyed by history entry, observes height for
up to two seconds, and user interaction cancels late restoration. Unmount
releases observers/listeners/timers and restores browser scroll policy.

`ProtectedRoute` keeps pathname + query + hash in `returnUrl`, without mounting
protected content during initialization. `useAuthReturnPath` validates internal
returns and prevents returning into authentication routes. Login, registration,
registration confirmation and profile completion carry that intent in the URL;
a completed profile returns to the destination with current terms gates intact,
and `/complete-profile` sends an already onboarded account straight there. The
registered email travels to `register/success` in navigation state, never in the
URL; an older `?email=` link is moved into state, and without an address the page
asks for one before resending. An invalid or used verification link offers a new
link and sign-in. Sign-in and registration ignore repeated submits while one is in
flight, and registration without accepted terms says so and focuses the checkbox.
Changing the password ends every session (backend `sessionVersion`), so the web
signs out and opens `/login`; the new password follows the registration policy
before it is sent.

## Anonymous startup and terms verification

`AuthProvider` starts `initSession` without blocking the page. Without an access token, the application
uses `authService.restoreSession`: 204 from the web adapter means no session,
not a validation error or expired session; `/auth/me` is not queried in that case.
Concurrent startup in the same generation shares restoration and profile loading.
Logout/login change generation and discard late responses. Renewal for a
protected operation stays strict: absence does not mean valid credentials.
HttpOnly cookie, Origin, CSRF header and rotation are preserved; no local hint
is treated as proof of a session or acceptance.

`TermsGate` blocks content with a neutral status while awaiting the server's
answer. Consent text/checkbox/buttons appear only after confirmation that they
are needed. An already accepted agreement proceeds directly to content; errors
retain blocking and recovery, while legal/contact routes remain exempt.
Registration retains its review and explicit consent.
