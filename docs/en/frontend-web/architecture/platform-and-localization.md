# Web platform, configuration, localization and UI

## Configuration and trust boundaries

Vite resolves aliases, base and variables in `vite.config.ts`. Development uses
port 3000 and an `/api` proxy to local backend. `VITE_BASE_PATH` controls bundle
base and `VITE_GENERATE_SOURCEMAP=true` enables sourcemaps.

`dev:mock` enables MSW/fixtures, not real authorization or persistence checks.
HTTP client configures URL and timeout; methods can declare overrides.

OAuth client IDs and public URLs are not secrets. Passwords, refresh tokens,
private keys and backend credentials do not belong in public build variables.
Images and personal payloads are not canonical documentation content.

## Persistence and temporary resources

Only UI preferences and non-secret coordination markers use localStorage.
Access and identity remain in memory; refresh uses a backend HttpOnly cookie.
`persistence.ts` removes legacy credentials during migration. QueryClient retains responses in memory. Object URLs for
private submission-image blobs are revoked when detail changes or closes.

Browsers provide File/Blob for uploads. Backend validates size, format and
authorization; preview is not file publication.

## Language resolution

i18next starts in the saved language (`vinnot.language.v1` in localStorage);
without a supported saved choice it starts from the first browser language
(`navigator.languages`) that maps to `es-AR` (any `es-*`) or `en-US` (any
`en-*`), and otherwise in `es-AR` (`initialLanguage.ts`). Each locale file is a separate chunk loaded
on demand: the app renders after the active language arrives (`i18nReady`), and
a switch downloads the other language before the interface changes. A tab left
open across a deploy still asks for the previous build's chunks, which are gone: on
Vite's `vite:preloadError` the page reloads once to load the new build
(`infrastructure/platform/staleBundleReload.ts`). A mark in sessionStorage stops a
loop (no second reload within a minute), and with blocked storage the error is left
alone. Both files
carry the same keys (checked by `i18n.test.ts`), so no fallback language is
loaded. Each language change is persisted through
`languagePreference.storage.ts` and mirrored on `<html lang>`; with blocked
storage the change applies to the current view only. The browser language only
picks the first language; it is never persisted until the visitor switches. AI hooks map the
active language's `en` prefix to `en`, otherwise to `es`.

### Account language and time zone

While a session is active, `AccountLocaleSync` (mounted inside `AuthProvider`)
runs `useAccountLocaleSync`, which calls `usersService.syncAccountLocale` after
each login, social login or restored session, whenever the interface
language changes, and when the page becomes visible or focused again with a
different browser time zone. The service maps the UI language with `toPreferredLanguage`
(`en-*` to `en`, otherwise `es`), reads the browser zone through
`timezoneGateway` (`Intl.DateTimeFormat().resolvedOptions().timeZone`) and sends
`PATCH /users/me/preferences`. If the server rejects the zone
(`INVALID_TIMEZONE`) it retries with the language only. The first check of a
session sends nothing when the account (`GET /auth/me`: `preferredLanguage`,
`timezone`) already stores that language and zone (`accountLocaleUpToDate` in
`@domain/user/accountLocale`). Failures are swallowed:
the sync never blocks login or the language switch, and the next login retries.
The backend uses these values as the notification locale and time zone.

react-i18next resolves UI resources. Backend selects semantic AI content through
`language`; components do not translate it.

Every API request sends the `Accept-Language` header with the active language
(`en-*` to `en`, everything else to `es`): `I18nProvider` injects the i18next
language through `configureHttpLanguage`, and the `withAcceptLanguage`
interceptor (`acceptLanguage.ts`) adds it on every axios instance. The backend
localizes some texts from it, such as reason labels; AI methods also send
`language`. Available dictionaries do not certify
that every component string uses i18n. Scope is verified through keys and
consumers; commercial names and user input are not automatically translated.

### Country names

The catalog stores one Spanish name per country (`countries.name`, keyed by the
lowercase ISO code), and the API returns only that name. `domain/location/countryNames.ts`
holds the table of the 116 seeded countries (ISO code → `{ es, en }`) and
`localizeCountryName(name, language)`, which matches the stored name, the English name
or the code ignoring case and accents (including the `MG` row, shown as Madagascar)
and returns the name in the interface language; an unknown name is shown as stored.
The `useCountryName` hook reads the language from i18next and is used only for
displayed text: wine search, wineries, routes and their sidebar, wine cards and
details, events nearby, the event area, and the admin pickers and tables. Values sent
back to the API (filters, form values, ids) keep the stored name.

The wine detail shows allergens in the interface language: a stored code
(`SULFITES`) or a Spanish or English word (`wine.allergens.ts`) resolves to the
code and its label; an unknown value is shown as stored. The alcohol percentage
uses the interface decimal separator, like the rating. The free-text catalog
pairing is shown as stored only when its `foodPairingLanguage` matches the
interface language (or the API sends no language); otherwise the detail shows the
pairings of the AI profile in the interface language (`wine.quick-info.ts`), or no
pairing when that profile has none.

### Form validation messages

The schemas in `domain/user/user.validators.ts` (sign-in, registration, password
recovery, username) report i18n keys (`auth.*`) instead of text, with no
i18next dependency. Pages translate them where they are shown with `fieldErrorMessage`
(`presentation/feedback/fieldErrorMessage.ts`), which also translates the field error
set from a server response (`auth.errors.invalidField`). The password strength meter
uses `auth.passwordWeak`, `auth.passwordMedium` and `auth.passwordStrong`. Server error
messages are never shown: the `presentation/feedback` helpers pick a key from the code
and status. Messages kept in state (sign-in, registration and account-action results,
upload, map and payment-connection errors) are stored as how to translate them
(`useLocalizedMessage`), never as translated text, so switching the language also
switches a message already on screen. Example placeholders (`common.examples.*`) are
localized too.

### Administrative panel language

Review, submission, report and pending-publication dates, statistics and admin
counts use the active language. The route editor translates stops and GPS status.
The event form shared with partners uses ES/EN resources for fields, registration,
geocoding and explicit validations. `createEventFormSchema` accepts a translator;
date/capacity rules remain unchanged. `EventDateTimeField` selects an ES/EN locale
for its calendar and text, preserving the local `YYYY-MM-DDTHH:mm` value without
converting its time zone.

`EventFormLocalization.test.tsx` checks the picker, registration settings and date
rules with real resources. Translated labels retain the original API codes. Names
and user-provided text are not translated automatically; these tests do not
certify the entire product UI.

## Capabilities and permissions

| Capability | Integration |
|---|---|
| Social identity | Social service and web SDK adapter |
| Location | Browser geolocation |
| Geocoding | Client/service transforming queries or coordinates |
| Maps | Platform components and external-map links |
| Camera/OCR | Exclusive to the mobile application |
| Files | File/Blob and multipart |

Denied permission differs from provider error. Location does not authorize
access. OAuth must match platform bundle/origin and callback; frontend does not
manage backend-provider private keys.

## Theme, accessibility and animation

ThemeProvider applies the `dark` class for light/dark/system selection and
observes `prefers-color-scheme` in system mode.

The [visual system](../../shared/design/visual-system.md) defines hierarchy and
tokens. Accessibility review includes label/role, focus, large text, keyboard,
modals and safe areas. These are test criteria, not automatic certification from
shared components.

AI animations convey presentation stages, not OpenAI percentage telemetry.
The web plays the watercolor `AiProcessScene` (see
[imagery](../../shared/design/imagery.md#ai-loading-scenes)) while the request
is pending; the steps advance on a timer, the last one waits for the answer, and
reduced motion shows each scene's final pose. The HTTP timeout is a separate
mechanism.

## Build and compatibility

Build executes TypeScript and Vite; deployment publishes artifacts without EAS.
The scan route invites users to download mobile; it neither captures nor
recognizes images. Web and mobile have independent delivery lifecycles.

## Notices and status messages

The `ToastProvider` owns ephemeral state and retains the `addToast/removeToast` API.
`ToastContainer` manages each notice's presentation and lifecycle.
The shared `AlertBanner` surface serves both toasts and inline messages,
including login, registration and contact. It uses Poppins, the wine palette,
light cards with soft borders and Lucide icons, without emojis or saturated color blocks.

Toasts sit at the top right, respecting safe areas and available width.
Entrance takes 240 ms with opacity and an eight-pixel translation; exit takes
180 ms. `prefers-reduced-motion` disables animations. The close button has an
ES/EN label, visible focus and a 44-pixel target. Errors/warnings use
`role=alert`; information/success use `role=status`. Text wraps without truncation.

Each notice has an independent timer (four seconds by default; six for errors).
The `duration` contract still allows an explicit duration or persistence with
zero or a negative value. Hover and keyboard focus pause the remaining time
without restarting it. Unmount cancels expiration/exit timers.
Inline notices do not expire and preserve consumer titles, content and actions.
Validation, requests, field errors and business confirmations are unchanged.

## Evidence

- [src/presentation/components/feedback/ToastContainer.tsx](../../../../frontend-react/src/presentation/components/feedback/ToastContainer.tsx)
- [src/presentation/components/feedback/AlertBanner.tsx](../../../../frontend-react/src/presentation/components/feedback/AlertBanner.tsx)
- [vite.config.ts](../../../../frontend-react/vite.config.ts)
- [src/shared/i18n/index.ts](../../../../frontend-react/src/shared/i18n/index.ts)
- [src/presentation/stores/persistence.ts](../../../../frontend-react/src/presentation/stores/persistence.ts)
- [src/app/providers/ThemeProvider.tsx](../../../../frontend-react/src/app/providers/ThemeProvider.tsx)
- [src/infrastructure/identity/socialIdentity.gateway.ts](../../../../frontend-react/src/infrastructure/identity/socialIdentity.gateway.ts)

## Shared visual identity with native

`VinnotBrand` uses the grape cluster and Vinnot wordmark from the owner's SVGs
kept in `frontend-mobile/assets/brand`; transparent PNG
derivatives under 30 KB each are served from `images/brand`. CSS masks apply
theme color without distorting artwork; the accessible name is “Vinnot”. Header,
menu, footer and account screens use this brand. PNG/ICO favicons derive from
the beige-background icon.

Home and `AuthEditorialPanel` use `src/shared/assets/home-hero.webp`, derived
from native artwork, with a burgundy contrast overlay. The four categories use
the WebP glasses in `src/shared/assets/glasses` and preserve the existing `type`
filters. `brandAssets` centralizes hero, glasses and brand (`mark`/`wordmark` in
`public/images/brand`); a test verifies byte equality of glasses and brand
against the mobile originals, and of the hero against the app's
`common/main.webp`. Glasses are lazy loaded; the hero receives high fetch priority.

State and section illustrations come from `src/shared/illustrations.ts` (30
keys). Mobile declares the same keys for the same files, and a test verifies key
names, byte equality with the app copies, the 260 kB budget, transparency and
the real proportion of each image. The 2026-11 audit added `updateRequired`,
`paymentNotCompleted`, `cameraPermission` and `sessionExpired` (4:3 scenes) and
`paymentConfirmed`, `refund`, `emailLetter`, `privateCellar`, `aiProfileEmpty`,
`mapUnavailable` and `eventCancelled` (1:1 still lifes).
`illustrationAspectRatio` gives the width/height of each key, so
`IllustratedState` reserves the real box instead of a list of square kinds; the
`session` state shows `sessionExpired`. Illustrations are decorative (`alt=""`):
the heading and description beside them carry the meaning.

Error states reuse them. `RouteErrorBoundary` wraps both the AppShell outlet and
the whole route tree, so a render failure on a page outside the shell (sign-in,
payment return, partner payments) shows the 500 scene with Retry instead of a
blank page. A failed read shows the scene of its kind (`stateIllustration` in
`presentation/feedback/illustratedState.ts`): through `QueryErrorState` (Home
social sections) or, when the block keeps its own copy, through `EmptyState`
(tickets, terms, wine comparison, `AdminQueryError`). `EmptyState compact` keeps
small blocks such as admin tables close to their previous size. Every not-found
state uses `notFound` (wine, winery, route, event, ticket). Sign-in shows
`sessionExpired` with "Your session has expired" when the previous session ended
because its refresh was rejected, never on a first visit.

Waiting, empty and action states use them too. The payment return shows one
scene per receipt: `paymentConfirmed`, `timeout` (pending or under review),
`paymentNotCompleted`, `refund` (refund pending or refunded) and `server` when
the receipt cannot be read. `AuthActionLayout` takes an optional `illustration`:
`emailLetter` on email verification, the check-your-email page, password
recovery, email change confirmation and unsubscribe, and `winery` on onboarding.
The AI profile shows `aiProfileEmpty` before a profile exists and the scene of
the failure kind on errors; the taste quiz save error shows `server`; an empty
compare slot shows `noWines`; the map box shows `mapUnavailable` inside its
reserved height; `EventStateNotice` marks cancelled (`eventCancelled`) and
postponed (`timeout`) events and tickets. Compact empty states cover the blocked
users list and the admin tables and panels (wines, wineries, events, routes,
reviews, users, submissions, social post queue and detail, announcement history,
push engagement and app version changes). Small inline hints keep text only.
On the public profile, the reviews and cellar sections show `QueryErrorState`
with Retry when they fail to load, and a hidden cellar shows `privateCellar`;
an empty comment thread shows a compact `noReviews`. The partner payments page
passes its state to `AuthActionLayout`: `paymentConfirmed` when connected or the
Mercado Pago return succeeded, `timeout` while the return is finishing,
`paymentNotCompleted` after a failed connection, and `partnerEvents` before
connecting; signing in stays plain. In the event editor, `PaymentAccountStatus`
marks a connected account with a small `paymentConfirmed` and a failed status
check with a small `server`.

Poppins 400/500/600/700 is hosted in `public/fonts/poppins`, with
`font-display: swap` and its licence included. No external font provider is
requested. The responsive composition preserves presentation, use-case and
transport contracts: authentication and permissions are unchanged.

## Location, sharing and time-derived states

Location follows browser gateway → application service → shared hook. The gateway
has a ten-second watchdog independent of browser permission waiting and discards
late results. Query cache retains a result or denial for five minutes. Reverse
geocoding uses the existing SDK, with a ten-second bound and no second provider
or REST fallback. No IP lookup is used. Fallback allows manual country selection.

`useShareLink` delegates to application/gateway: cancellation does not report
success, failed clipboard writes report failure, and unavailable capability is
distinct from success. `useCurrentTime` updates every thirty seconds and on
focus/visibility return; dates use the active locale. Zero coordinates are valid;
missing coordinates are null and are not converted to (0,0).

`Modal` manages a stack, initial/trapped/restored focus, top-modal Escape,
inert/aria-hidden background and scroll locking. When the control that opened a dialog
is gone on close, or disappears right after (a rejected registration, a cancelled
event), focus moves to the nearest control still on the page instead of the document
body. Leaving the palate sliders returns focus to «Adjust». The header language and
account menus announce their popup (`aria-haspopup`, `aria-expanded`,
`aria-controls`), close on Escape returning focus to their button, and close on an
outside click. Each «Unblock» button names the person it unblocks. The cellar, add-to-cellar,
compare-search and admin overlays (forms, AI confirmations, user actions and
submission detail) use `Modal`; `AdminFormDialog` ignores outside clicks so forms
are not discarded. The profile avatar is a keyboard-operable button. Tests do not replace a real
screen-reader review. Admin inputs/actions and event notices use ES/EN keys.

### Grape-cluster loading animation

The loading mark paints grapes upward from the base in a gentle 3.4-second
cycle, holds the full color and fades before repeating; leaves start in the same faint tone and paint at the end of the upward fill.
It is not server completion telemetry and never delays a ready response. Web
uses a CSS mask/keyframes without JavaScript timers; mobile uses one Reanimated
UI value and cancels animation on unmount. Reduced motion shows the complete
static mark (mobile reads the preference at startup). Animation runs only during
loading/initialization; headers, footers, forms and installed icons remain static.
Launcher icons and native splash cannot run this UI animation.
