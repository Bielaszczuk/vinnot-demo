# Complete HTTP API catalog

## Scope and source of truth

The Spring Boot API is published under the `/api` context path. Locally the base
is `http://localhost:8080/api`; development uses
`https://api-dev.vinnot.com/api` and production uses `https://api.vinnot.com/api`. Swagger UI and OpenAPI are available, when the
profile enables them, at `/swagger-ui.html` and `/api-docs` relative to that
base. The browser asks for a username and password: the email and password of
an active, verified Vinnot ADMIN account.

This catalog was checked against controller `@RequestMapping`, method mappings
and `@PreAuthorize` annotations. Request and response records remain the
field-level source of truth.

## Conventions

Public contact: `POST /support/requests` receives an idempotent UUID enquiry and returns 202; no public reads or session requirement. Categories, errors and retention: [support](../../modules/support/architecture.md).

- JSON for normal operations; `multipart/form-data` for avatar, scanning, label
  image and submission.
- `GET` reads; `POST` creates or executes an action; `PATCH` changes fields/state;
  `DELETE` deletes or cancels. `PUT` semantics are defined by each DTO/handler:
  partner accepts optional fields and applies a partial update.
- JWT is sent as `Authorization: Bearer <access-token>`.
- Identifiers are UUIDs except reference catalogs.
- Domain dates use ISO-8601 transport and are stored as instants.
- Paginated lists use zero-based `page` and `size`; additional filters are
  described by each use case.
- `X-Request-ID` is accepted or generated and returned for correlation.
- Rate limiting exposes `X-RateLimit-Limit`, `X-RateLimit-Remaining` and, when
  blocked, `Retry-After`.

Pagination, byte, dimension and transport timeout limits are described in
[resource protection](resource-protection.md). `PageQuery`-based queries reject
sizes above 200 and overflowing offsets; stricter public policies retain
their own limits.

## Access legend

| Mark | Access |
|---|---|
| Public | No session required |
| User | Authenticated identity required |
| Authority | Named authority or ownership rule required |
| Admin | `ADMIN` role required |

The session requirement for `GET /wines/**`, `/wineries/**`, `/events/**` and
`/wine-routes/**` is defined in `SecurityConfig`. Method annotations reinforce
writes and ownership. `/wines/submissions/**` is declared before the
catalog rule; both workflows require a session.

## Authentication — `/auth`

The browser adapter adds POST `/auth/web/login`, `/auth/web/social`,
`/auth/web/refresh` and `/auth/web/logout`, requiring an allowed Origin and
`X-Vinnot-Web-Session: 1`. Refresh is returned only through an HttpOnly cookie,
never JSON. Logout returns 204. Refresh without a cookie or legacy credential
returns 204 with no body or Set-Cookie (normal anonymous startup); a valid session
returns access/tokenType/expiresIn/user and rotates the cookie. A present invalid
credential still fails with 422 INVALID_TOKEN; it is not treated as absence. When
the token can never refresh again (unknown, expired, ended by sign-out, a password
change or a newer session version, or an account that is deactivated, locked or
unverified, with that code instead) the response also expires the cookie, so
anonymous loads stop retrying it; a rotated token that is still live, which may be
a parallel refresh that lost the race, keeps the cookie, and so does an ended token
sent in the legacy body rather than as the cookie. Login/social return access/tokenType/expiresIn/user.
POST `/auth/reauthenticate` requires a session and one credential (password or a
fresh linked Google/Apple token), returning a five-minute `{proof}` for
`X-Admin-Reauthentication`. See the
[identity contract](authentication-and-identity.md).

| Method | Path | Access | Result |
|---|---|---|---|
| `POST` | `/auth/register` | Public | Registers credentials and triggers verification |
| `POST` | `/auth/login` | Public | Canonical access/refresh session and expiration |
| `POST` | `/auth/social` | Public | Verifies Google/Apple/Facebook and links/creates identity |
| `POST` | `/auth/refresh` | Public with refresh token | Rotates refresh token and issues a new session |
| `POST` | `/auth/logout` | Public with refresh token | Revokes the presented refresh token; an optional `pushToken` forgets this device for the session's account even when the session expired, or only that exact token when the refresh token is unknown |
| `GET` | `/auth/me` | User | Current authenticated user; `hasPassword` says whether the owner chose the password |
| `POST` | `/auth/forgot-password` | Public | Requests recovery without account enumeration |
| `POST` | `/auth/reset-password/validate` | Public | Validates a token without consuming it |
| `POST` | `/auth/reset-password` | Public | Consumes token and replaces password |
| `POST` | `/auth/verify-email` | Public | Consumes email-verification token |
| `POST` | `/auth/resend-verification` | Public | Resends verification under quota policy |
| `POST` | `/auth/email-change/confirm` | Public | Confirms pending email change |

Forgot password, reset password, verify email and resend verification answer
`{"code", "message"}`. Clients show their own copy for `code`
(`PASSWORD_RESET_LINK_SENT`, `PASSWORD_RESET`, `EMAIL_VERIFIED`,
`VERIFICATION_EMAIL_SENT`); `message` is only an English fallback.

`expiresIn` is the access-token lifetime in milliseconds. Credential and social
login return the same `AuthSessionResponse`. A deactivated account needs an
explicit reactivation confirmation; logout cannot retroactively invalidate an
already signed access JWT.

## Users — `/users`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/users` | Admin | Legacy paginated user list |
| `GET` | `/users/{id}` | Admin | Legacy private detail |
| `GET` | `/users/{userId}/stats` | Admin | User statistics |
| `GET` | `/users/me/stats` | User | Current-user statistics |
| `GET` | `/users/me/notification-preferences` | User | Notification preferences and marketing consent; each category also states `emailAvailable` and `pushAvailable` |
| `PUT` | `/users/me/notification-preferences` | User | Change notification choices and marketing consent |
| `PUT` | `/users/me/push-devices` | User | Register or refresh this device's Expo push token `{token, platform: IOS\|ANDROID, locale: es\|en, channels?: boolean}` (204). Called on every cold start; devices not registered for 120 days are purged. `channels: true` says the app created the per-category Android channels, so pushes use them instead of `default` |
| `DELETE` | `/users/me/push-devices` | User | Unregister this device `{token}` (204) |
| `GET` | `/users/me/event-area` | User | "Events near you" area `{kind: REGION\|APPROXIMATE, regionId, regionName}`; never a location (204 when none) |
| `PUT` | `/users/me/event-area` | User | Set the area: `{regionId}` from `/regions`, or `{latitude, longitude}` rounded server-side to 0.1° (~11 km) (204; 400 for both/neither, 404 unknown region) |
| `DELETE` | `/users/me/event-area` | User | Stop "events near you" (204) |
| `POST` | `/users/me/activity/views` | User | Record that a detail was opened `{kind: WINE\|ROUTE\|EVENT\|WINERY, id}` (204; 400 for an invalid `kind` or `id`; 404, storing nothing, when no content of that kind has the `id`). See [activity](../../modules/activity/README.md) |
| `POST` | `/users/me/activity/app-open` | User | Record an app open, optional `{}` body (204; the server keeps at most one per user every 30 minutes) |
| `POST` | `/users/me/push-opens` | User | Record that a push was opened `{ref, type}`: `ref` is the push key (at most 180 characters), `type` a `NotificationType` (204; once per `ref`; also counts as an app open; 400 when `ref` is missing or the type is unknown) |
| `GET` | `/users/me/points` | User | Points and seal: `{points, tier, nextTier, nextTierAt, tierFloor, todayEarned, dailyCap, pendingCelebration, showWelcome, recent}`; `recent` holds the last 20 entries `{id, source, points, createdAt, label}` (revocations as negative entries). See [points and seals](../../modules/gamification/README.md) |
| `POST` | `/users/me/points/celebrations` | User | `{tier}` marks that tier and any lower one as celebrated; `{welcome: true}` dismisses the welcome card (204) |
| `POST` | `/notifications/unsubscribe?token=` | Public (signed token) | One-click unsubscribe from one promotional category |
| `PATCH` | `/users/me` | User | Username, names (a blank first name when the account has one answers 400 `FIRST_NAME_REQUIRED`) and editable profile data, plus the optional social fields `bio` (at most 160 characters, 400 `BIO_TOO_LONG`) and `cellarVisibility` (`PUBLIC`, `FOLLOWERS` or `PRIVATE`, 400 `INVALID_CELLAR_VISIBILITY`) |
| `PATCH` | `/users/me/preferences` | User | Stores `preferredLanguage` (`es`/`en`) and IANA `timezone`; omitted fields are kept |
| `POST` | `/users/me/onboarding` | User | Completes/skips initial social-account setup |
| `POST` | `/users/me/avatar` | User, multipart | Validates and stores avatar |
| `POST` | `/users/me/change-password` | User | Requires the valid current password and a new 8–100 character password |
| `POST` | `/users/me/email-change` | User | Requests verification of a new email |
| `GET` | `/users/{id}/profile` | User | Deliberately limited public profile with the social fields `bio`, `tier`, `followersCount`, `followingCount`, `reviewsCount`, `cellarCount` (`null` when the cellar is hidden from the viewer), `cellarVisible`, `following`, `followsYou`, `affinityPercent`, `tasteWheel` and `tasteTraits` (quiz-derived values only on the caller's own profile); no `roles`, email or phone; 404 for a missing or inactive account or a block either way. Field rules: [users](../../modules/users/architecture.md) |
| `GET` | `/users/{userId}/reviews` | User | The member's approved reviews (`UserReviewResponse`), newest first; `page`, `size` (at most 50) |
| `GET` | `/users/{userId}/cellar` | User | The member's cellar (`PublicCellarWineResponse` `{id, wine, vintage, rating, addedAt}`), newest first; `page`, `size` (at most 50); 403 `CELLAR_NOT_VISIBLE` when the owner's setting hides it |
| `GET` | `/users/me/taste-quiz` | User | The caller's taste quiz wrapped as `{data, timestamp}`: `{status, answers, shouldPrompt}` |
| `PUT` | `/users/me/taste-quiz` | User | Body `{answers}` with an option for each of the five questions (204; a retake overwrites; 400 `INVALID_TASTE_QUIZ`) |
| `POST` | `/users/me/taste-quiz/skip` | User | Records `SKIPPED` only when the caller has no quiz yet (204) |
| `PUT` | `/users/me/taste-traits` | User | Body `{structure}`: a trait key to a whole score from 0 to 100, or `null` to clear it; traits left out are kept (204; 400 `INVALID_TASTE_ADJUSTMENT`) |
| `DELETE` | `/users/me/taste-traits` | User | Clears every manual trait value of the caller (204, idempotent) |
| `DELETE` | `/users/me` | User | Reversible deactivation and refresh revocation |
| `DELETE` | `/users/me/permanent` | User | Deletes the account; a linked Apple identity requires `appleAuthorizationCode` and `appleClientId`, revokes Apple, then deletes |

Email and avatar are not changed through generic `PATCH`. See the complete
[identity lifecycle](authentication-and-identity.md). Member reviews, cellar, taste quiz and
taste traits are served by the community module; their rules are in
[community](../../modules/community/architecture.md).

## Wines — `/wines`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/wines` | User | Main search, effective criteria and pagination |
| `GET` | `/wines/search` | User | Search alias using the same use case |
| `GET` | `/wines/{id}` | User | Enriched wine detail; `foodPairingLanguage` names the language of the free-text `foodPairing` (`"es"` or `null`), and `profileOverview` carries pairings per language. #568 adds `grapeComposition: [{grape, percent\|null}]\|null` (highest share first; `grapes` keeps the same names) and the wine's own `vineyardAltitudeMinMeters`/`vineyardAltitudeMaxMeters` (nullable); `GET /admin/wines/{id}` answers the same fields |
| `GET` | `/wines/highlights` | User | Bounded list: average DESC, review count DESC, ID ASC; default limit 4, maximum 10 |
| `GET` | `/wines/featured` | User | Paginated featured wines, ID ASC |
| `GET` | `/wines/top-rated` | User | Highest rated wines: average DESC, ID ASC |
| `GET` | `/wines/recent` | User | Recent additions: creation DESC, ID ASC |
| `GET` | `/wines/popular` | User | Popularity ranking: review count DESC, average DESC, ID ASC |
| `GET` | `/wines/recommended` | User | Current recommendations: featured first, average DESC, review count DESC, ID ASC |
| `GET` | `/wines/{id}/similar` | User | Similar wines for detail |
| `POST` | `/wines` | `WINE_CREATE` | Creates wine and returns ID/message; `vintage` from 1900 (an earlier one answers 400 `INVALID_VINTAGE` with `details[0].field` = `vintage`; after 2100, 400 `E1001`); same rules on `POST /admin/wines` |
| `PATCH` | `/wines/{id}` | `WINE_UPDATE` | Partial update; same `vintage` rules, applied only when the request changes the stored vintage, so a wine stored before 1900 still saves with its vintage sent back unchanged; same rules on `PATCH /admin/wines/{id}` |
| `DELETE` | `/wines/{id}` | `WINE_DELETE` | Physical `deleteById`; relations follow Flyway foreign keys |
| `PATCH` | `/wines/{id}/toggle-featured` | `WINE_UPDATE` | Toggles featured state |
| `POST` | `/wines/scan` | User, multipart | Recognizes label and ranks catalog; optional `barcode`; returns `scanId` |
| `POST` | `/wines/scans/{scanId}/feedback` | User, JSON | Stores the verdict on one of the caller's scans; 204 |
| `POST` | `/wines/{id}/label-image` | User, multipart | Completes a missing image after identity/safety validation |

Effective search criteria are text, type, country, region, winery and grape,
plus the optional refinements `vintage` (exact, 1800 to 2100), `minPrice` and
`maxPrice` (zero or more, `minPrice` not above `maxPrice`; the wine's price range
must reach `minPrice` and start at or below `maxPrice`, so wines without a price
are left out), `minRating` (0 to 5, average rating at least that value) and
`featured` (`true` only featured wines, `false` only the others). `sortBy`
(`name`, `vintage`, `price` or `priceMin`, `priceMax`, `rating` or
`ratingAverage`, `created_at` or `createdAt`, case-insensitive) with
`sortDirection` (`asc`, the default, or `desc`) replaces the default order
(relevance with text, name without it); ties follow relevance, then name, then
ID (a creation-date order without text ties by ID only), and wines without a
vintage or price go last. A value outside its range
answers 422 `INVALID_SEARCH_RANGE`; an unknown `sortBy` or `sortDirection`
answers 422 `INVALID_SEARCH_OPTION`. The handler passes these fields and
pagination to searchAdvanced; public policy caps size at 20 and the window at
500. A country or region name that matches no reference row returns an empty
page. `GET /wines` and `GET /wines/search` answer the usual page fields plus
`totalExact`: search totals are counted only up to the page that was read, so
`totalItems` is a lower bound (or the 500 cap, or a statistics estimate without
filters) while `totalExact` is `false`, and the exact count once it is `true`
(last page reached within the window). Clients show a non-exact total as
"more than". The read model combines wine/winery and
uses containment first when any word is up to three characters. See
[search](../../modules/wines/architecture.md) and
[backend scanning](../../modules/wines/architecture.md).

Label scanning contract ([UC-WIN-05](../../modules/wines/use-cases/uc-win-05-scan-label.md)):

| Operation | Contract | Errors |
|---|---|---|
| `POST /wines/scan` | Parts `image`, repeatable `observedText` and optional `barcode` (8, 12, 13 or 14 digits with a valid GS1 check digit). A barcode confirmed for one active wine by at least two members, and by more members than any other wine, answers `EXACT_MATCH` without AI. The response `{outcome, confidence, wine, suggestions, candidates, extractedData, scanId}` carries `scanId` (`null` when the scan was not recorded) | 400 `INVALID_LABEL_BARCODE`, `INVALID_LABEL_IMAGE`, `LABEL_IMAGE_RESOLUTION_TOO_LOW` (short edge under 320 px or long edge under 720 px), `LABEL_IMAGE_TOO_DARK`, `LABEL_IMAGE_TOO_BRIGHT`, `LABEL_IMAGE_OUT_OF_FOCUS`, `INVALID_LABEL_TEXT`; 429; 503 `IMAGE_PROCESSING_BUSY` (after waiting up to 2 s), `AI_CAPACITY_EXCEEDED` (after waiting up to 4 s), `LABEL_SCAN_TIMEOUT`, `LABEL_CATALOG_UNAVAILABLE`, `LABEL_RECOGNITION_UNAVAILABLE` |
| `POST /wines/scans/{scanId}/feedback` | Body `{"verdict": "CONFIRMED" \| "CORRECTED" \| "NOT_IN_CATALOG", "wineId": "<uuid or null>"}`. `wineId` is required for `CONFIRMED` and `CORRECTED` and must be `null` for `NOT_IN_CATALOG`; `CONFIRMED` must name the scan's exact match. Sending it again replaces the previous verdict. Only `CONFIRMED` records the caller's barcode confirmation; `CORRECTED` on an exact match files a catalog quality report | 400 `INVALID_SCAN_FEEDBACK`; 404 `SCAN_NOT_FOUND` (unknown or another member's scan), `WINE_NOT_FOUND` (unknown or inactive wine) |

## Wine proposals — `/wines/submissions`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/wines/submissions` | User | Lists only owned proposals |
| `GET` | `/wines/submissions/{id}` | Owner | Own detail and state |
| `POST` | `/wines/submissions` | User, multipart | Proposes an unknown wine with data and, optionally, the label photo (without one it waits for review) |

The request requires `wineName`, `wineryName` and `image`; type, grape, country,
region, vintage and other catalog fields are optional. The response may report
automatic publication, linked duplicate or human review. Rejection and
correction requests are later decisions of the administrative endpoint.

## Wineries — `/wineries`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/wineries` | User | Searches and pages active wineries; `%`, `_` and `\` in the text match literally |
| `GET` | `/wineries/{id}` | User | Detail with location and metrics |
| `POST` | `/wineries` | `WINERY_CREATE` | Creates winery |
| `PUT` | `/wineries/{id}` | `WINERY_UPDATE` | Updates supported full data |
| `PATCH` | `/wineries/{id}/coordinates` | `WINERY_UPDATE` | Completes missing coordinates |
| `DELETE` | `/wineries/{id}` | `WINERY_DELETE` | Deletes winery |

Coordinate update is focused and does not silently replace existing coordinates.
Create and update (here and under `/admin/wineries`) answer 422 `COUNTRY_NOT_FOUND`
or `REGION_NOT_FOUND` for an unknown `countryId` or `regionId`, and 400
`INVALID_COORDINATES` when only one of latitude and longitude is sent.

## Reviews — `/wines/{wineId}/reviews`

| Method | Suffix | Access | Purpose |
|---|---|---|---|
| `GET` | `` | User | Paginated approved reviews; authors also see their pending/rejected content |
| `GET` | `/mine` | User | Returns only `hasReview` for the authenticated identity |
| `POST` | `` | `REVIEW_CREATE` | Creates one review per user/wine and publishes it as `APPROVED`; optional tasted `vintage` |
| `PATCH` | `/{id}` | Author or Admin | Changes rating/title/comment/vintage; an approved review stays `APPROVED`, a pending or rejected one returns to `PENDING` |
| `DELETE` | `/{id}` | `REVIEW_DELETE[_OWN]` | Deletes and recalculates metrics |
| `POST` | `/{id}/like` | User | Creates unique like; idempotent, answers `{message, liked, likesCount}` |
| `DELETE` | `/{id}/like` | User | Removes own like; idempotent, answers `{message, liked, likesCount}`; without an own like, a review not approved or behind a block answers 404 |
| `GET` | `/{id}/comments` | User | Lists approved comments; authors also see their own pending/rejected content |
| `POST` | `/{id}/comments` | User | Adds a 1–2000 character comment, published as `APPROVED` |
| `DELETE` | `/{id}/comments/{commentId}` | Author or authorized moderator | Deletes comment |

The tasted vintage is optional on both reviews and cellar entries. Requests accept
`vintage` (integer, `1800`–`2100`; the domain also rejects years after next year,
`INVALID_VINTAGE`). On `PATCH`, an omitted or `null` `vintage` keeps the stored value,
`clearVintage: true` removes it (and wins over a supplied `vintage`), and any other
`vintage` replaces it. `ReviewResponse` and `CellarWineResponse` expose the tasted
vintage as top-level `vintage`; the nested `wine.vintage` stays the catalog vintage.
A review with a vintage copies it to the author's cellar entry together with rating
and notes; a review without one leaves the cellar vintage unchanged.

Review and cellar `rating` goes from `0.1` to `5.0` with at most one decimal; any other
scale or a value outside that range is rejected. Syncing a review to the cellar keeps the
decimal. Every author object (`ReviewResponse.ReviewerInfo`, comments and admin reviews)
adds `badgeTier`, the seal key or `null` when the account is locked or inactive; it is
loaded in batch per page.

## Community — `/community`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/community/reports` | User | Creates report and returns a private receipt; a `WINE` target or the `CATALOG_QUALITY` reason answers 422 `REPORT_NOT_ALLOWED` |
| `GET` | `/community/reports/mine` | User | Reporter cases without private evidence |
| `GET` | `/community/overview` | User | Own activity overview |
| `GET` | `/community/blocks` | User | Blocks created by the user |
| `PUT` | `/community/blocks/{userId}` | User | Idempotent block |
| `DELETE` | `/community/blocks/{userId}` | User | Idempotent unblock |
| `PUT` | `/community/follows/{userId}` | User | Idempotent follow (204); 400 `SELF_FOLLOW` for yourself; 404 for a missing, inactive or blocked member |
| `DELETE` | `/community/follows/{userId}` | User | Idempotent unfollow (204); 400 `SELF_FOLLOW` for yourself |
| `GET` | `/community/users/{userId}/followers` | User | Followers (`FollowUserResponse` `{id, username, displayName, avatarUrl, tier, following}`), newest follow first, without members blocked either way; `page`, `size` (at most 50) |
| `GET` | `/community/users/{userId}/following` | User | Members the user follows, same shape and rules as followers |
| `GET` | `/community/suggestions?size` | User | Members to follow (`SuggestedUserResponse` `{id, username, displayName, avatarUrl, tier, affinityPercent, reviewsCount}`); `size` 1 to 20, default 10 |
| `GET` | `/community/feed` | User | Approved reviews of followed members (`UserReviewResponse`), newest first; `page`, `size` (at most 50) |

Review and comment publication, blocking, follows and retention are defined in
[community](../../modules/community/architecture.md). Blocking does not hide events/routes
and does not replace authorization: product reads require a session. Being MODERATOR does not grant review editing.

## Cellar — `/cellar`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/cellar` | `CELLAR_MANAGE_OWN` | Current cellar with wine projection |
| `GET` | `/cellar/user/{userId}` | Owner with `CELLAR_MANAGE_OWN` or `ADMIN` | Cellar corresponding to the supplied UUID |
| `GET` | `/cellar/stats` | `CELLAR_MANAGE_OWN` | Current cellar metrics |
| `GET` | `/cellar/user/{userId}/stats` | Owner with `CELLAR_MANAGE_OWN` or `ADMIN` | Metrics corresponding to the supplied UUID |
| `POST` | `/cellar` | `CELLAR_MANAGE_OWN` | Adds unique user/wine relation; optional tasted `vintage` |
| `PATCH` | `/cellar/{id}` | Owner | Personal rating (`0.1`–`5.0`, one decimal), price, notes and tasted `vintage` (`clearVintage` removes it) |
| `DELETE` | `/cellar/{id}` | Owner | Removes entry |

## Events — `/events`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/events` | User | Future catalog by text/type/location |
| `GET` | `/events/{id}` | User | Detail; `publiclyVisible` says whether the event has a public page (published at least once and not a draft); `organizerName` is the organizer account's display name (`null` when the account is gone); `websiteUrl`, `contactEmail` and `contactPhone` are the organizer contact |
| `GET` | `/events/upcoming` | User | Upcoming events |
| `GET` | `/events/nearby` | User | Latitude/longitude/radius search |
| `GET` | `/events/discovery` | User | Nearby or distance-ordered alternatives |
| `GET` | `/events/my-events` | User | Events organized by current identity |
| `POST` | `/events` | `EVENT_CREATE` | Creates with organizer from JWT |
| `PATCH` | `/events/{id}` | `EVENT_UPDATE[_OWN]` | Updates with ownership; asking for `CANCELLED` answers 400 `USE_CANCEL_ENDPOINT` |
| `PATCH` | `/events/{id}/publish` | `EVENT_UPDATE[_OWN]` | Publishes |
| `PATCH` | `/events/{id}/cancel` | `EVENT_UPDATE[_OWN]` | Cancels; optional body `{"reasonCode", "note"}` (`reason` still read as its earlier name); an unknown code answers 400 `E1001` with field `details` |
| `DELETE` | `/events/{id}` | `EVENT_DELETE[_OWN]` | Deletes/cancels under domain rules |
| `GET` | `/events/{eventId}/registrations` | Organizer/Admin | Reviews paginated requests |
| `GET` | `/events/{eventId}/registrations/me` | User | Own active registration, with the same `contactActionUrl` the registration returned (`null` without event contact data) and `lastPaymentAttemptStatus` |
| `POST` | `/events/{eventId}/register` | User | Requests capacity for a party |
| `PATCH` | `/events/{eventId}/registrations/{registrationId}` | Organizer/Admin | Approves, rejects, waitlists or validates payment; body `action`, optional `organizerNoteCode` (preset reason for `REJECT`/`WAITLIST`; otherwise 400 `INVALID_ORGANIZER_NOTE_CODE`) and free-text `organizerNote` |
| `POST` | `/events/registrations/{registrationId}/confirm-attendance` | Owner | Confirms temporary hold |
| `POST` | `/events/registrations/{registrationId}/report-payment` | Owner | Reports transfer/QR payment |
| `DELETE` | `/events/{eventId}/register` | Owner | Cancels registration and releases capacity |
| `GET` | `/me/tickets` | User | Paginated own tickets (`page`, `size`, default 20) |
| `GET` | `/me/tickets/{id}` | User | Own ticket detail |

Tickets and `/events/{eventId}/registrations/me` carry a nullable `lastPaymentAttemptStatus`: the Mercado Pago status of the registration's latest observed payment (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`, `REFUNDED`, `CHARGED_BACK`, `IN_MEDIATION`). The credited payment wins over a later declined duplicate; `null` means no payment was observed. A declined card leaves the registration in `AWAITING_PAYMENT`/`PENDING` with `lastPaymentAttemptStatus: "REJECTED"`, so clients can say the payment was rejected. The list reads it in the same query, without one lookup per ticket.

Event detail and summaries return `currentAttendees` (confirmed), `heldAttendees` (held while awaiting payment or attendee confirmation) and `availableSpots` (`maxAttendees` minus both, `null` without a limit); an event with `availableSpots` 0 is full even when `currentAttendees` is below the limit.

Event links on create and update (`POST /events`, `PATCH /events/{id}`, `POST /partner/events`, `PUT /partner/events/{id}` and the administrative event endpoints): `websiteUrl` and `paymentQrUrl` must be `https` URLs, otherwise 400 `EVENT_URL_NOT_HTTPS`. `imageUrl` must be a managed cover (`/api/uploads/covers/<id>.webp`) or an `https` URL whose host is the storage public host (`app.storage.r2.public-base-url`) or one listed in `app.events.image-hosts` (`EVENT_IMAGE_HOSTS`); otherwise 400 `EVENT_URL_NOT_HTTPS` (not `https`) or 400 `EVENT_IMAGE_HOST_NOT_ALLOWED`. A value equal to the one already stored is accepted as is, so events saved before these rules keep their links; reads never rewrite them.

## Payments — Mercado Pago

Controllers exist only when `app.payments.enabled` is true; all except account
connection also require `app.payments.settlement-enabled`, and checkout also
requires `app.payments.checkout-enabled`. Responses use `Cache-Control: no-store`.

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/events/{eventId}/registrations/{registrationId}/checkout` | User | Optional body `{returnToApp}`; returns `{attemptId, checkoutUrl}`, 202 while the URL is not ready |
| `GET` | `/payments/events/{eventId}/registrations` | `PARTNER` or `ADMIN` | Payment/refund status for 1–50 `registrationIds` of an owned event (ADMIN: any event) |
| `GET` | `/payments/mercadopago/account` | `PARTNER` or `ADMIN` | `{connected, environment, commissionBasisPoints, commissionPercent}` |
| `POST` | `/payments/mercadopago/account/connect` | `PARTNER` or `ADMIN` | Optional body `{returnToApp}`; returns `{authorizationUrl}` |
| `POST` | `/payments/mercadopago/account/complete` | `PARTNER` or `ADMIN` | Exchanges `state`/`code` for the authenticated organizer; 204 |
| `POST` | `/payments/mercadopago/connection/callback` | Public | Completes OAuth from the single-use `state`; returns `{returnToApp}` |
| `GET` | `/payments/receipt?token=` | Public | Receipt status only, without amounts or identities |
| `POST` | `/payments/checkouts/{attemptId}/refund` | `PARTNER` or `ADMIN` | Requests a refund, or requests again one Mercado Pago rejected; 202 |
| `POST` | `/payments/mercadopago/webhooks/{attemptId}` | Public, signed | Wakes reconciliation for that attempt; invalid signature returns 401 |
| `POST` | `/payments/mercadopago/webhooks` | Public, signed | Application notification for an already known payment |

## Shared links — `/share`

`GET`/`HEAD` `/share`, `/share/en`, `/share/{path}/{id}` and
`/share/{path}/{id}/en` are public and return `no-store` HTML previews.
`path` is `wines`, `events` or `wine-routes`; unknown content returns 404.

## Wine routes — `/wine-routes`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/wine-routes?search=&country=&region=&difficulty=&page=&size=` | User | Searches published routes; every filter is optional and they combine. `search` matches part of the name ignoring case, `country` and `region` are exact, and `difficulty` is `SHORT`, `MEDIUM` or `LONG` (any other value answers 400 `INVALID_REQUEST`) |
| `GET` | `/wine-routes/{id}` | User | Detail and ordered stops |
| `GET` | `/wine-routes/hierarchy` | User | Country/region/subregion hierarchy |
| `GET` | `/wine-routes/countries` | User | Countries present |
| `GET` | `/wine-routes/countries/{country}/regions` | User | Regions present |
| `GET` | `/wine-routes/countries/{country}/regions/{region}/subregions` | User | Subregions present |
| `POST` | `/wine-routes` | `WINE_ROUTE_CREATE` | Creates draft |
| `POST` | `/wine-routes/{routeId}/stops` | `WINE_ROUTE_UPDATE[_OWN]` | Adds a stop and persists the route |

Route responses name the stored `PUBLISHED` status `active` (`draft`, `active`,
`archived`); requests accept `published` or `active`. Every stop of a published
route needs latitude and longitude: publishing, replacing its stops or adding a
stop without them answers 422 `ROUTE_STOP_COORDINATES_REQUIRED` (also under
`/admin/routes`). When the stops of an already published route are replaced, a stop
without coordinates sent back unchanged from a stored one (same name, description,
type, address and duration, in any position) is kept, so routes published before this
rule keep saving; a new or changed stop still needs them.

## AI — profiles and comparisons

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/wines/{id}/ai-profile?language=` | User | Reads cache, never generates; 404 when there is no profile or the person cannot see the wine |
| `GET` | `/wines/{id}/ai-profile/status?language=` | User | Complete-bundle status; 404 when the person cannot see the wine |
| `POST` | `/wines/{id}/ai-profile` | User | Ensures `es`/`en` bundle; idempotent when complete; 404 when the person cannot see the wine |
| `POST` | `/wines/{id}/ai-profile/generate` | `WINE_UPDATE` | Forces administrative regeneration |
| `PATCH` | `/wines/{id}/ai-profile` | `WINE_UPDATE` | Manual correction by language |
| `POST` | `/wines/compare` | User | Compares distinct wines and reuses bilingual cache |

Changing language must not trigger another paid call: normal generation persists
all supported languages in one operation.

## Partner — `/partner/events`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/partner/events?search=&page=&size=` | `EVENT_CREATE` | Owned events in any state, newest first; the optional `search` is trimmed and matches the title, venue, city, region or country ignoring case, and a blank one lists every owned event |
| `POST` | `/partner/events` | `EVENT_CREATE` | Creates through event domain; links follow the event rules (400 `EVENT_URL_NOT_HTTPS`, `EVENT_IMAGE_HOST_NOT_ALLOWED`) |
| `PUT` | `/partner/events/{id}` | `EVENT_UPDATE[_OWN]` | Updates owned event; `clearFields` empties optional fields; asking for `CANCELLED` answers 400 `USE_CANCEL_ENDPOINT` |
| `DELETE` | `/partner/events/{id}` | `EVENT_DELETE[_OWN]` | Cancels owned event; same optional body as `PATCH /events/{id}/cancel` |

## Administration — `/admin`

Catalog, submission and moderation controllers accept `ADMIN` or `MODERATOR`.
`/admin/users/**`, `/admin/notifications/**`, `/admin/app-versions/**` and wine, winery, event and route deletion require `ADMIN`.
Publication decisions also require `REVIEW_DELETE`; removal through a report
requires that authority as well. Ownership and conflict-of-interest rules still
apply within the use case.

| Resource | Operations |
|---|---|
| `/admin/stats` | `GET` aggregate dashboard; `totalUsers`, `activeUsers` and `users` are `null` unless the caller is `ADMIN` |
| `/admin/catalog-images` | `POST` JPEG/PNG dataUrl; returns imageUrl; ADMIN or MODERATOR |
| `/admin/wines` | `GET` list, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}`, `POST /{id}/toggle-featured`, `POST /{id}/toggle-active`. #568: `POST` and `PATCH` accept optional `grapeComposition: [{grape, percent}]` (percent integer 1-100 or null, total at most 100, no repeated grape; when present it also sets `grapes`, highest share first; `[]` means the wine has no grapes and removes both) and `vineyardAltitudeMinMeters`/`vineyardAltitudeMaxMeters` (0-6000, min at most max, both or neither; one value is min = max). 400 `INVALID_GRAPE_COMPOSITION` or `INVALID_VINEYARD_ALTITUDE`. On `PATCH`, `clearFields` may name `grapeComposition` (the grapes stay) and the two altitude fields; sending only one altitude end keeps the stored other end |
| `/admin/wineries` | `GET` list, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `/admin/events` | `GET` list, `GET /{id}`, `POST`, `PATCH /{id}` (asking for `CANCELLED` answers 400 `USE_CANCEL_ENDPOINT`), `DELETE /{id}` and `PATCH /{id}/cancel` (same optional cancellation body as `/events/{id}/cancel`), `PATCH /{id}/publish` |
| `/admin/routes` | `GET` list, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}`, `POST /{routeId}/stops`, `PATCH /{id}/publish`, `PATCH /{id}/archive` |
| `/admin/users` | `GET` list (each user adds `points` and `badgeTier`), `GET /{id}`, `PATCH /{id}`, `DELETE /{id}`, `PUT /{id}/role`, `POST /{id}/assign-role`, `/ban`, `/unban` |
| `/admin/notifications/push` | `GET` provider, switches and recent changes, `PUT /types/{type}` `{enabled}`, `GET /metrics?days=1\|7\|30`, `GET /engagement?days=1\|7\|30` (engagement pushes sent, opened, opted out and held out per type; served by `EngagementAdministrationController` in the `engagement` module) |
| `/admin/notifications/announcements` | `GET` history (each send with its audience, `countryId` included), `POST` send (202; optional body `requestId` UUID makes it idempotent, a repeat returns the first send; `audience.countryId` optional), `POST /preview`, `POST /test`, `GET /reach?kind&email&push[&language&regionId&countryId&role]` |
| `/admin/app-versions` | `GET` the minimum app version of `IOS` and `ANDROID` (always both, in that order: `platform`, `minimumVersion`, `updatedAt`, `updatedBy` email, each `null` until first set) and the 20 latest `recentChanges`, newest first; `PUT /{platform}` `{minimumVersion}` sets `major.minor.patch` or clears it with `null`, needs `X-Admin-Reauthentication` and returns the same body; an unknown platform answers 400 `NOT_AN_APP_PLATFORM`, an invalid version 400 `INVALID_APP_VERSION`; saving the same value records no change |
| `/admin/reviews` | `GET` list (the author adds `badgeTier`), `GET /{id}`, `DELETE /{id}` |
| `/admin/community/reports` | `GET` queue (each case adds nullable `authorUsername`, `reviewerUsername`, `targetLabel`, `relatedTargetId` and `relatedTargetLabel`; catalog quality reports have no reporter and name the other wine in `relatedTargetId`), `GET /overview`, `PATCH /{id}`, `POST /{id}/remove-content` |
| `/admin/review-publications` | `GET` pending content (each item adds nullable `authorUsername` and `wineName`), `POST /{type}/{id}` decision with expected revision and, for a rejection, a preset `reasonCode` |
| `/admin/wine-submissions` | `GET` list, `GET /{id}`, `GET /{id}/image`, `PATCH /{id}/decision` with `{decision, reasonCode, note?}` (`reason` still read as the earlier free text); an unknown code or one for another decision answers 400 `E1001` with field `reasonCode`; the es/en preset labels sent as `reason` map to their codes; details add nullable `decisionReasonCode`, and a preset stored without text fills `reviewReason` in the `Accept-Language` language (es by default) ([Proposed wines](../../modules/wines/submissions.md#administrative-decisions)) |
| `/admin/wine-catalog-suggestions` | #563. `GET ?page=0&size=20` (size up to 100, else 422 `INVALID_PAGINATION`) pending AI catalog suggestions, oldest first, as a page of `{id, wineId, wineName, wineryName, field: GRAPES\|REGION\|COUNTRY\|ALTITUDE, proposedValue, proposedValues[], proposedComposition: [{grape, percent\|null}]\|null, proposedAltitude: {minMeters, maxMeters}\|null, sources: [{url, title\|null}], confidence: HIGH\|MEDIUM, status, catalogMatch: {id, name}\|null, createdAt, reviewedAt}`; `catalogMatch` is the single catalog region or country the proposed name matches (always null for grapes and altitudes). #568: every suggestion carries at least one verified source; `HIGH` means sources on two or more sites, `MEDIUM` one; approving `GRAPES` writes the shares and the grapes, approving `ALTITUDE` the wine's vineyard range. `POST /{id}/approve` optional body `{catalogId}` applies the value to the wine and answers the suggestion `APPROVED`; `POST /{id}/reject` answers it `REJECTED`. 404 unknown suggestion; 422 `CATALOG_SUGGESTION_ALREADY_REVIEWED`, `CATALOG_SUGGESTION_OUTDATED` (the wine already has that field) or `CATALOG_SUGGESTION_UNRESOLVED` (no single catalog match: send `catalogId`); 400 `INVALID_CATALOG_SUGGESTION_CHOICE` (unknown `catalogId`, a region of another country than the wine, or `catalogId` on grapes or an altitude) ([AI architecture](../../modules/ai/architecture.md#catalog-suggestions-for-missing-data)) |
| `/admin/social-posts` | `ADMIN` only (#489, #492, #497, #510). `GET ?status=&from=&to=&page=0&size=20` social post queue ordered by `scheduledFor` (all filters optional), `GET /{id}`, `POST /plan` plans the next 14 days and answers `{created, from, to}`, `POST /{id}/approve`, `POST /{id}/reject` optional `{reason, detail}` (#556: `reason` one of `FACT_ERROR`, `CONFUSING`, `OFF_TONE`, `REPETITIVE`, `WEAK_VISUALS`, `WRONG_TIMING`, `OTHER`; `detail` only with `OTHER`, optional, up to 500 characters and never only spaces; a `reason` that is not a code is kept as `OTHER` with that text as `detail`, cut at a word boundary to fit 500 characters, so older clients keep working; otherwise 400 `INVALID_REJECT_REASON`), `PUT /{id}` replaces one language's copy `{language: es\|en, hook, slides: [SLIDE], caption, hashtags, altText, cta}` (400 `INVALID_POST_COPY` when a limit breaks or a slide design is invalid; a `VERSUS` slide without both `spot` and `versusSpot` answers it with `details: [{field: "slides[i]", reason: "SLIDE_VERSUS_SPOTS", message}]`, checked on write only, so posts stored or generated without them keep loading; 400 `INVALID_POST_LANGUAGE` without a valid language), `POST /{id}/regenerate`, `POST /{id}/illustration` requests a new illustration (202), `PUT /{id}/schedule` `{scheduledFor}` moves a post that has not started publishing to a future ISO-8601 instant (200 with the post; 400 without a valid instant, 400 `SOCIAL_POST_SCHEDULE_NOT_FUTURE`, 409 `SOCIAL_POST_DATE_TAKEN` when another post goes out that Argentina date, 409 `INVALID_POST_TRANSITION` for a `SCHEDULED`, `PUBLISHED` or `FAILED` post), `POST /{id}/publish-now` starts publishing an `APPROVED` post on every enabled network at once, ignoring the networks' not-before times (202 with the post `SCHEDULED`; 409 `SOCIAL_PUBLISHING_OFF`, `INVALID_POST_TRANSITION` or `SOCIAL_POST_MEDIA_NOT_READY`), `POST /{id}/publications/{network}/retry` publishes again on a failed network (`network` case-insensitive: `instagram`, `facebook`, `threads`, `tiktok`; 202 with the post; 409 `INVALID_PUBLICATION_TRANSITION` when that network is not `FAILED`, 409 `INVALID_POST_TRANSITION` when the slides are not ready, 409 `SOCIAL_PUBLISHING_OFF` with publishing or the network off, 400 `INVALID_REQUEST` for an unknown network, 404 without a publication on that network); an action that does not fit the status answers 409 `INVALID_POST_TRANSITION` (also editing, regenerating, rejecting or requesting an illustration on a `SCHEDULED` or `PUBLISHED` post). `GET /wine-days?year=` the year's calendar with resolved `date`. `GET /pillars` pillars in rotation order `{code, nameEs, nameEn, weight, active, autoApprove, performance: {measuredPosts, views, interactions, factor}, autoApproveGloballyEnabled}` (`factor` 1.0 is neutral; `autoApproveGloballyEnabled`, #556, is whether the auto-approval job runs at all, `MARKETING_AUTO_APPROVE_ENABLED` with marketing on: while false a pillar's `autoApprove` approves nothing); `PUT /pillars/{code}/auto-approve` and `PUT /pillars/{code}/active` with `{enabled: boolean}` answer 200 with the pillar, 400 without `enabled`, 404 for an unknown code and, when switching off the last active rotating pillar, 409 `LAST_ROTATING_PILLAR`. Each post: `{id, status, scheduledFor, pillar, wineDay, copies: {es, en}, generation, review, media, publishing, publications, createdAt, updatedAt}`; each copy is `{hook, slides: [SLIDE], caption, hashtags, altText, cta, illustration}` and SLIDE (#556) is `{title, body, layout: SPOT\|CHART\|VERSUS\|null, spot, versusSpot, chart: {kind: DOTS\|BARS\|SCALE, from, to, rows: [{label, value, versus}]}\|null}`: `title` is the headline (≤ 40) and `body` the caption strip (≤ 160); a slide without `layout` has no design (stored before #556) and the other design fields are null; `spot` (any layout) and `versusSpot` (only `VERSUS`) are codes of the closed spot catalog (`soil-limestone`, `soil-clay`, `soil-granite`, `soil-slate`, `sun-climate`, `relief-altitude`, `rain`, `barrel`, `steel-tank`, `map-vineyard`, `vine-spring`, `vine-summer`, `vine-autumn`, `vine-winter`, `thermometer`, `grape-malbec`, `grape-cabernet-sauvignon`, `grape-merlot`, `grape-syrah`, `grape-tempranillo`, `grape-pinot-noir`, `grape-chardonnay`, `grape-sauvignon-blanc`, `grape-torrontes`, `glass-white`, `glass-rose`, `glass-red`, `glass-orange`, `aroma-red-fruit`, `aroma-black-fruit`, `aroma-citrus`, `aroma-floral`, `aroma-spice`, `aroma-wood`, `food-cheese`, `food-red-meat`, `food-poultry`, `food-fish`, `food-vegetables`, `food-dessert`); `chart` is required on `CHART` (rows without `versus`), optional on `VERSUS` (`DOTS` or `BARS`, every row with `versus`) and absent on `SPOT`, with 1 to 5 rows, labels and scale ends ≤ 24, values 1 to 5 and `from`/`to` required on `SCALE`; on `PUT` the layout and chart kind are case-insensitive and an unknown layout, spot or chart kind is 400 `INVALID_POST_COPY`; `review` adds `automatic` (approved by its pillar, no reviewer, `reason = AUTO_APPROVED`), nullable `reviewedByName` and `editedByName` (the reviewer's and editor's usernames, beside `reviewedByEmail` and `editedByEmail`) and `reasonDetail` (#556: a rejection's `reason` is its code and `reasonDetail` the detail of `OTHER`, else null; a rejection stored before #556 answers `OTHER` with the text typed then as `reasonDetail`); `media` is `{status: PENDING\|READY\|FAILED, source: AI\|FALLBACK, error, illustrationReason, heroUrl, slides: {es, en}, updatedAt}` with `{instagram[], tiktok[], renderedFor}` per language, or `null`; `publishing` is `{startedAt, finishedAt, error}` or `null` until it starts; `publications[]` is `{network, status: QUEUED\|PUBLISHING\|PUBLISHED\|DRAFT_SENT\|FAILED, externalId, permalink, attempts, error, publishedAt, metrics}` with `metrics` `{views, reach, likes, comments, saves, shares, follows}` (a null value is a metric the network does not give) or `null` before the first reading |
| `/admin/social-accounts` | `ADMIN` only (#510). `GET` one row per network, always the four: `{network, mode: CONFIG\|OAUTH, configured, connected, accountId, displayName, status: CONNECTED\|REFRESH_FAILED\|null, expiresAt, lastError}`, never a token; `GET /{network}/connect` returns `{authorizeUrl}` for Threads or TikTok (422 `SOCIAL_ACCOUNT_NOT_OAUTH` for Instagram and Facebook, 422 `SOCIAL_ACCOUNT_NOT_CONFIGURED` without the network's app, 422 `SOCIAL_ACCOUNT_ENCRYPTION_KEY_MISSING` without an encryption key); `DELETE /{network}` removes the connected account (204; 404 when there was none; 409 `SOCIAL_ACCOUNT_CONFIGURED_BY_SECRETS` for Instagram and Facebook); an unknown network answers 404 |

The social media agent's OAuth redirect is public: `GET /public/social-accounts/{network}/callback?code=&state=&error=`
(#510) consumes the single-use `state` and always answers 302 to `<frontend>/admin/social-posts?account=<network>&result=connected|error`
(or `?result=error` for an unknown network), with `Cache-Control: no-store` and `Referrer-Policy: no-referrer`, without the code,
the `state` or a token. It is the redirect URI registered in Threads and TikTok
([social networks setup](../../infra/guides/social-networks-setup.md)).

Submission decisions can approve as new wine, merge with existing, reject or
request corrections. Reviewer, reason and timestamp are audited.

API-only operations: the web and the app do not call `PATCH /admin/events/{id}/publish`,
`PATCH /admin/events/{id}/cancel`, `POST /admin/routes/{routeId}/stops`,
`PATCH /admin/routes/{id}/publish` or `PATCH /admin/routes/{id}/archive`. Both clients publish
and archive through `PATCH /{id}` with the new `status`, cancel events through `DELETE /{id}`
and edit stops by sending the full list in `PATCH /admin/routes/{id}`. These endpoints remain
for Swagger and scripts, with the same authorization and domain rules
([administration](../../modules/admin/architecture.md)).

### Staff list order

The paginated staff lists accept two optional parameters (#556): `sortBy`, one of the list's column keys below,
and `sortDirection`, `asc` (default) or `desc`; both ignore case. The order covers the whole result before
`page` and `size` cut it, and ties end with the row ID, so offset pages neither repeat nor skip rows. Fields
marked "empty last" put rows without a value last in both directions, and a text that is empty or only spaces
counts as no value; status and type columns order by their code. Without `sortBy` each list keeps its previous order and `sortDirection` is ignored, whatever its value. An unknown key, or an unknown direction sent with a `sortBy`, answers 400 `E1001`
with `details[0].field` = `sortBy` or `sortDirection` and `details[0].message` listing the accepted values.

| List | Default order | `sortBy` keys |
|---|---|---|
| `GET /admin/wines` | name | `name`, `wineType` (then name), `ratingAverage`, `isActive` (ascending: inactive first, then name) |
| `GET /admin/wineries` | name | `name`, `establishedYear` (empty last) |
| `GET /admin/events` | soonest start, then newest | `title`, `type`, `status`, `startDate`, `locationCity` (empty last), `currentAttendees` |
| `GET /admin/routes` | newest | `name`, `status`, `estimatedDuration` (the Duration column: category Short, Medium, Long, then minutes; routes without a category last) |
| `GET /admin/users` | username | `username`, `email`, `status` (lock flag then active flag; ascending: disabled, active, locked), `lastLoginAt` (never signed in last) |
| `GET /admin/reviews` | newest | `rating`, `title` (empty last), `likesCount`, `createdAt` |
| `GET /admin/wine-submissions` | newest | `wineName`, `wineryName`, `status`, `createdAt` |

Columns computed from other modules (user points and role, review author and wine, winery wine count, route
stop count, submission author) and composite columns (country/region, days/km, price range, wine winery) are
not sortable. The announcement history, push metrics and engagement tables are not paginated, so the web sorts
them in the browser. With text or a filter, a wine order applies to the matching wines; the unfiltered staff
wine list merges active and inactive wines read through partial indexes (see
[query performance](../data/query-performance.md)).

## Terms and acceptance — `/legal`

`GET /legal/terms/current` and `GET /legal/terms/versions/{version}` are public
and accept `locale=es|en`. `GET /legal/acceptance` and
`POST /legal/acceptance` require a session. Selection contains version,
language, hash and affirmative acceptance. `POST /auth/register` accepts the
same object in `termsAcceptance`. In both, a language other than `es` or `en`
answers 422 `LEGAL_LOCALE_INVALID` and stores nothing. No target account is accepted from the
client; identity comes from the authenticated principal.

Full contracts and gradual rollout:
[contract acceptance](../../modules/legal/architecture.md).

## App update policy — `/app-versions`

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/app-versions/minimum` | Public | `{ios, android}`: the minimum supported mobile app version per platform, or `null` when no build is blocked |

The mobile app calls it on launch and on returning to the foreground, without a
session. Pending terms do not block it. The value is read from the database on
every request, so a change made in `/admin/app-versions` applies without a deploy.

## Reference data, files and health

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/reference/wine-types` | User | Active wine types |
| `GET` | `/reference/event-types` | User | Event types |
| `GET` | `/reference/event-statuses` | User | Event statuses |
| `GET` | `/grape-types` | User | Active grapes |
| `GET` | `/regions/countries` | User | Countries |
| `GET` | `/regions` | User | Regions; each adds nullable `averageAltitudeMeters` (#563) and the vineyard altitude range `altitudeMinMeters`, `altitudeMaxMeters`, `altitudeTypicalMeters` (#567, nullable until a reviewed seed fills them) |
| `GET` | `/regions/country/{countryId}` | User | Country regions |
| `GET` | `/uploads/avatars/{filename}` | Public, validated | Serves a public avatar from private storage |
| `GET` | `/uploads/wine-labels/{filename}` | Public, validated | Serves published label |
| `POST` | `/uploads/covers` | Event or route create/update permission according to `kind` | Multipart `kind=EVENT\|WINE_ROUTE` and `file`; returns ID, URL and WebP dimensions |
| `GET` | `/uploads/covers/{id}.webp` | Resource visibility/owner/staff | Managed cover; `no-store`; private drafts return 404 without access, and so does a name that is not a cover ID |
| `GET` | `/uploads/social/{key}` | Public, validated | Social post slide or illustration with local or S3 storage (#492); `image/jpeg` or `image/png`, public immutable one-year cache; an invalid or missing key returns 404. With R2 the `images.vinnot.com` Worker serves them |
| `GET` | `/health` | Public | Application health |
| `GET` | `/version` | Public | Name/version/timestamp |
| `GET` | `/actuator/health` | Public | Spring operational health |

Quarantined images are not served from `/uploads`; only the protected admin
endpoint can retrieve them and it sets no-cache headers. New R2 avatars and labels use
`images.vinnot.com` URLs; the Worker exposes neither quarantine nor covers.
An expired cover Bearer returns 401 to refresh the session; requests without
credentials use public-visibility checks. [Image contract](../use-cases/uploads-and-reference-data.md).

## Error response

The `GlobalExceptionHandler.ErrorResponse` body contains `timestamp`, `path`, `status`, `code`, `message` and `details`. Bean Validation adds field details; a JSON field or parameter with a value of the wrong type (such as an unknown enum name) answers 400 `INVALID_REQUEST` with `details` naming the field and the accepted values. A `DomainException` that names what broke its rule answers it in `details` too (`field`, `reason`, `message`; for example `SLIDE_VERSUS_SPOTS` under `INVALID_POST_COPY`); other domain errors keep `details` null. Unparseable dates answer 400 `INVALID_DATE`, uploads over the multipart limit 413 `REQUEST_BODY_TOO_LARGE`, a unique violation 409 `DUPLICATE_ENTRY` and any other integrity violation 409 `DATA_INTEGRITY_VIOLATION`. `requestId` is not a field of this record: correlation is returned in `X-Request-ID` and used in logs/MDC. Pre-MVC filters have their own writers. Exact mappings are described in [errors](errors-transactions-and-consistency.md).

## Catalog maintenance

When a controller changes, update:

1. OpenAPI and MVC/security test;
2. web/mobile client and DTO when it consumes the operation;
3. this catalog in both languages;
4. affected use-case and data model documentation;
5. rate limit and permissions if exposure or cost changes.
