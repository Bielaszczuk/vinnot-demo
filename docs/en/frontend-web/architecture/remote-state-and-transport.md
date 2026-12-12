# Web remote state and transport

## Ownership and composition

TanStack Query owns remote responses and loading/error states. Redux owns
identity and preferences. Forms and modals are presentation state.
`QueryProvider` creates a QueryClient with five-minute staleTime, thirty-minute
gcTime, one query retry and no automatic focus refetch. `shouldRetryQuery` skips
that retry for client errors that answer the same every time (`4xx` except `408`
and `429`), so a malformed or unknown id shows its not-found state at once.
Mutations have no global retry policy.

The graph is page → ViewModel/hook → service → DTO client → Axios. A mapper
normalizes responses before rendering. Application services use concrete
infrastructure dependencies; this is not an unimplemented port-injection container.

## Cache identity

`queryKeys.ts` centralizes hierarchical keys:

| Family | Significant arguments |
|---|---|
| wines | search parameters (under `searches()`); ID for detail |
| reviews | wine, page and filter; review ID for comments |
| AI profile/status | wine ID and language |
| compare | ID A, ID B and language; root independent from wines |
| events | filters or position/radius (`allNearby()`, `allDiscovery()`); event for own registration and organizer payments |
| wineries / wineRoutes | filters, ID, geographic hierarchy |
| cellar / users | cellar filters and own statistics |
| admin / partner | resource, filters/page and detail ID |
| community | member, then reports, blocks, moderation, publications or overview |
| tickets / payments | ticket page or ID; receipt token; payment account per member |
| device | device location; country of a position |

Every hook builds its keys from `queryKeys.ts`; invalidation predicates compare
against a family root (`queryKeys.events.all[0]`), never a repeated literal. The
admin social posts and social accounts factories extend `queryKeys.admin.all`.

Keys are built from hook arguments, not HTTP URLs. Different keys isolate
in-memory responses; they do not guarantee cancellation of previous requests
or preservation of every filter in the browser URL.

## Mutations and invalidation

Module hooks declare `onSuccess` and invalidate families or details. Every
review and cellar mutation (create, edit and delete a review; quick add, edit
and remove a cellar entry) calls `invalidateTastingViews` (`tastingCache.ts`),
because the backend keeps a review and its cellar entry in sync: it marks stale
the wine detail when known, wine search and lists, the cellar, the member's own
public profile with its reviews and cellar, own statistics and points, pending
moderation and the admin review views. Editing or removing a cellar entry that
another device already removed (404) refreshes the same views, so its card goes
away, and says the wine was no longer in the cellar. The cellar forms check the
API limits before sending (price zero or more and below 100,000,000, notes up to
10,000 characters) and show server field errors on their fields. Admin and partner have separate
namespaces. The exact scope is defined in mutation hooks,
not inferred from similar public and administrative endpoints.

Partner event creation/editing/deletion invalidates partner lists, public lists,
nearby, discovery, event administration and statistics. Editing/deletion also
invalidates that event's public detail, including registrations, without affecting
other event details or the wine catalog. This only runs on success, never on
`onError`. The mutation awaits refresh of invalidated active queries before
completing its success callback.

```mermaid
sequenceDiagram
    participant V as ViewModel
    participant M as Mutation hook
    participant S as Service
    participant B as Backend
    participant Q as QueryClient
    V->>M: input
    M->>S: execute
    S->>B: request DTO
    alt success
        B-->>S: response
        S-->>M: mapped model
        M->>Q: invalidate declared keys
        Q-->>V: refreshed query result
    else failure
        B-->>M: normalized error
        M-->>V: mutation error
    end
```

[View the full “Mutations and invalidation” diagram](https://images.vinnot.com/docs/diagrams/v1/en/frontend-web-architecture-remote-state-and-transport-af293e1bd60d.svg)

## Transport and session

`infrastructure/http/http.ts` configures base URL, timeout and Bearer.
Auth injects an access-token getter, refresh and expiration callback.
The first eligible 401 initiates refresh; concurrent requests wait and replay
with the new token. `/auth/*` and already-retried requests are excluded.

Session bootstrap is separate from the interceptor: the store requests
access using the `/auth/web/refresh` cookie, then `/auth/me`. See
[authentication](../../modules/users/architecture.md).
Every API request carries `Accept-Language` with the current app language
(`es-AR` → `es`, `en-US` → `en`), so the backend can localize texts such as
reason labels. `I18nProvider` injects a getter of the i18n language through
`configureHttpLanguage` (`infrastructure/http/acceptLanguage.ts`), so the header
follows a language switch without the transport importing i18n; the public
clients without session (payment callback, receipts) come from
`createPublicApiHttp` and send it too. AI methods still send `language`.
After a language switch, `useLocalizedQueryRefresh` invalidates the queries listed
in `languageDependentQueryKeys` (`queryKeys.ts`), today only the admin wine
submissions, whose reason labels the backend localizes; the rest of the cache is
language independent and stays.

## Cache, network and recovery

`keepPreviousData` retains data across argument changes. `isLoading`,
`isFetching`, previous results and current results have distinct meanings.
Consumers select which state to render. `enabled` controls conditional queries,
such as detail without an ID.

Comparison is a cache query even though it uses POST transport. Its hook disables
automatic retry and focus, reconnect and remount refetching; its `compare` root
isolates it from `wines` catalog invalidations. A new selection/language without
a cached entry starts a request. On failure, the page keeps both selections and
names the cause: no connection, timeout, too many requests, service unavailable
or a generic failure, each with an explicit retry and a loading indicator; a wine
that no longer exists asks for another wine instead of a retry. Screens present results; backend
decides AI reuse, permissions and persistent consistency.

AuthProvider clears QueryClient on identity change or session termination.
Cache and access are in memory; localStorage stores neither tokens nor queries.
Cookie mutations use Web Locks across tabs and a per-tab queue. If browser privacy
policy denies the Locks API with `SecurityError` before the operation starts,
only the per-tab queue remains available. An operation that already started is
never repeated through this fallback. Denied cookies prevent session restoration
after reload; tokens are not moved into another storage mechanism to bypass that choice.

## Evidence

- [Keys](../../../../frontend-react/src/presentation/hooks/queries/queryKeys.ts)
- [Transport](../../../../frontend-react/src/infrastructure/http/http.ts)
- [Session provider](../../../../frontend-react/src/app/providers/AuthProvider.tsx)
- [Comparison](../../../../frontend-react/src/presentation/hooks/queries/wine/useWineComparison.ts)
- [HTTP diagrams](../diagrams/server-state-and-http.md)
