# Mobile remote state, operations and transport

## Composition and responsibility

`presentation/store/api.ts` declares `appApi` with `createApi` and
`fakeBaseQuery<ApiError>`. Its reducer and middleware are integrated into Redux.
This application has no TanStack QueryClient.

Feature hooks build a `QueryRequest` or `MutationRequest`. The key identifies
an application operation, not an HTTP endpoint.
`application/operations/queryHandlers.ts` and `mutationHandlers.ts` select
the service. Services transform input, invoke clients and return mapped models.
Only clients know methods, endpoint paths and DTOs.

## Query contract

| Field/state | Meaning |
|---|---|
| `key` | Name declared in `queryOperationKeys`, such as `wine.list` |
| `params` | Serializable arguments: filters, page, ID or language |
| `skipToken` | No query subscription, for example without a detail ID |
| `data` | Last available hook result |
| `currentData` | Result for the current argument |
| `isLoading` | Initial load without a result |
| `isFetching` | Request in flight, including refresh with previous data |
| `refetch` | Explicit repetition of the subscribed query |

`useTypedQuery` and `useTypedQueryList` adapt generic results to feature types.
`useTypedQuery` also accepts a `pollingInterval`; the admin announcement history
uses it only while a send is still being delivered.
Hook types do not validate payloads at runtime; normalization belongs to services
and mappers.

`wine.list` keeps the search contract of the backend: a plain text search sends
only `search` (plus the type, grape, country or region the person picked) and
never a default `sortBy`, vintage, price, rating or featured flag, because any of
them moves the backend off its relevance path. Its page keeps `totalExact`: when
false the count reads «More than N wines…», whatever N is. Every search field
stops at 512 characters, the most the API accepts (`SEARCH_MAX_LENGTH`).

## Implemented invalidation

`queryTags` and `mutationTags` are pure application policies using operation keys
and parameters. The RTK adapter invalidates only after a mutation succeeds,
including `null`/204 results. Failure or cancellation does not imply changed data,
with one exception: a 404 from `social.follow`, `wine.review.toggleLike`,
`cellar.update` or `cellar.remove` means the profile, review or cellar entry on
screen is gone, so it invalidates the same tags as a success and the lists that
still show it refresh.

| Queried resource | Tag scope |
|---|---|
| Wine lists / winery wines | `Wines:LIST`; winery wines also provide `Wineries` |
| Wine detail | `Wines:<id>` |
| AI profile and availability | `WineProfiles:<id>`, shared across languages |
| Reviews and own review status | `WineReviews:<id>` |
| Comments | `WineComments:<wineId>` |
| Own submissions | `WineSubmissions` |
| Public, nearby and discovery events | `Events:LIST` |
| Event detail and registrations | `Events:<id>` |
| Administration | `Admin:<resource>`: wines, wineries, events, routes, users, reviews, submissions, stats, countries or regions |
| Admin notifications | `Admin:notifications.push`, `.metrics`, `.preview`, `.reach` and `.history`; a switch refreshes `notifications.push`, a test or send only `notifications.history` |
| Wineries, routes, cellar, user, partner and references | `Wineries`, `WineRoutes`, `Cellar`, `User`, `Partner`, `References` families |
| Community: receipts, blocks, overviews and queues | `Community` family |
| Social: public profile, followers, following, feed, suggestions, a profile's reviews and cellar | `Social` family; follow/unfollow, block, review, cellar and own-profile edits invalidate it |
| Current user's points and badges (`user.points`) | `Points` family; its own actions (`user.points.*`) invalidate it, as do the actions that can award or revoke points (review, like, comment, scan, add to cellar, register for an event, cancel a registration, confirm attendance or report a payment, edit the profile or avatar; `pointsTags`) |
| Comparison | No automatic invalidation tags |

Partner event creation/editing/deletion refreshes Partner, public events, the
affected detail when its ID is available, and administrative event management/statistics.
It does not invalidate users or wines. Reading a partner event invalidates nothing.
Admin operations retain public refreshes for their resource without invalidating
the entire panel. Reviews refresh ratings and cellar/user projections without
rereading AI profiles. Generating a profile refreshes that profile, availability
and catalog, without refreshing other wines' profiles. Operations without an ID
use the affected resource family, not an application-wide invalidation.

RTK Query refetches invalidated subscribed entries; unsubscribed entries are
discarded for a later read. This policy does not replace domain objects directly.
Scanning and comparing do not invalidate catalog data. Comparisons also opt out
of focus and reconnect refetching: requests are driven by user selection/retry.

A query whose last attempt failed provides no tags, so later writes do not run it
again (a failing catalog search no longer repeats after every review). It runs
again from its retry action, on focus, on reconnect, on pull to refresh or with
new arguments. The wine detail pull to refresh also refetches that wine's review
pages and own-review status (`useRefetchWineReviews`), failed ones included.

## Read and write sequence

```mermaid
sequenceDiagram
    participant UI as Screen / feature hook
    participant Q as appApi
    participant O as Application operations
    participant S as Application service
    participant C as HTTP client
    UI->>Q: key + params
    Q->>O: executeQueryOperation
    O->>S: invoke use-case-oriented method
    S->>C: DTO request
    C-->>S: raw response
    S-->>Q: mapped result
    Q-->>UI: query state
    UI->>Q: mutation key + params
    Q->>O: executeMutationOperation
    O-->>Q: result or normalized error
    alt success, including null result
        Q->>Q: invalidate affected resource tags
        Q-->>UI: subscribed queries update
    else failure or cancellation
        Q-->>UI: error, no invalidation
    end
```

[View the full “Read and write sequence” diagram](https://images.vinnot.com/docs/diagrams/v1/en/frontend-mobile-architecture-remote-state-and-transport-62231e761192.svg)

## Errors, retry and cancellation

`toApiError` retains available `message`, `status`, `code` and `details`.
Transport normalizes Axios failures; the scanner additionally classifies errors
to select messages. Recovery belongs to each workflow, not a uniform retry promise.
A detail read answered 404 or 400 (a malformed id such as `/wines/abc`) shows the
screen's not-found state without a retry (`retryableLoadError`); the wine detail
asks for its AI profile status and own-review status, and records the view, only
after the wine itself loaded. Review likes are idempotent (`{liked, likesCount}`);
a like on a review deleted meanwhile says «This review is no longer available.»
An edit of a cellar entry removed on another device says «This wine is no longer
in your cellar.» and closes the sheet; removing it again counts as removed.

Validation details (`details: [{field, message}]` of 400 `E1001` and 400
`INVALID_REQUEST`, or the legacy map) become per-field errors through
`serverFieldErrors`: each named field shows the translated «Check this field.»
and the server's English text never reaches the UI. The auth service uses it for
register and sign-in, and `getMutationFieldErrors` for mutations such as profile
edit and password change. Sign-up also marks a taken email or username
(`EMAIL_ALREADY_EXISTS`, `USERNAME_ALREADY_EXISTS`) on its field and scrolls back
to the error banner. Codes with their own copy include `ACCOUNT_LOCKED`,
`LEGAL_LOCALE_INVALID` (the terms are reloaded), `FIRST_NAME_REQUIRED`,
`USERNAME_ALREADY_EXISTS` on profile edit, `E2001` (wrong current password, marked
on that field) and `WEAK_PASSWORD` (marked on the new password); catalog forms add
`DATA_INTEGRITY_VIOLATION`, `INVALID_DATE` and `REQUEST_BODY_TOO_LARGE`, which image
uploads also show as «too large». A refresh answered with `ACCOUNT_DEACTIVATED`
ends the stored session like `ACCOUNT_LOCKED`.

`useOperationMutation` exposes RTK-promise cancellation. The dispatcher passes
`AbortSignal` to handlers and scanning propagates it through service/client.
The scan ViewModel also discards capture/OCR/responses from abandoned attempts.
Aborting transport does not guarantee stopping work already started on the
server; see [scan lifecycle](../diagrams/scan-lifecycle.md).

## Identity and application lifecycle

Login and social-login thunks reset `appApi` when establishing a session.
`clearSession` clears persistence and resets cache; the reducer clears identity
when that operation starts. `AuthProvider` injects token and refresh callbacks
into Axios so infrastructure does not depend on the store.

`refetchOnFocus` and `refetchOnReconnect` are configured in `appApi`. Store
listeners and native lifecycle wiring deliver focus events. The app has no native
network monitor, so the transport is the reconnect signal: a `NETWORK_ERROR`
marks the API offline and the next request that succeeds marks it online, which
refetches the mounted queries once. This configuration is not offline persistence
or background synchronization.

`GET /app-versions/minimum` goes through the shared `http` instance without
requiring a session: an expired token on that public path reaches the backend as
an anonymous call, so it does not start a refresh loop. Its client uses a shorter
timeout, and `useAppUpdateRequirement` treats any failure as "no minimum" (see
[navigation and state](./navigation-and-state.md)).

## Evidence and related reading

- [Redux API](../../../../frontend-mobile/src/presentation/store/api.ts)
- [Keys and tags](../../../../frontend-mobile/src/application/operations/types.ts)
- [Handlers](../../../../frontend-mobile/src/application/operations/queryHandlers.ts)
- [Mutation adapter](../../../../frontend-mobile/src/presentation/store/mutationAdapter.ts)
- [Session and account](../../modules/users/architecture.md)
