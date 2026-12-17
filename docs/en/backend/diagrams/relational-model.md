# Detailed ERD by context

## Notation and scope

This ERD describes the accumulated Flyway V1–V111 schema. It selects columns
relevant to identity, relationships, and invariants; the full attribute overview
is in the [data model](../data/database-model.md) and migrations. It is not a JPA
class diagram.

`PK` = primary key; `FK` = foreign key; `UK` = individual uniqueness.
A `NULL` comment marks an optional column. Composite unique keys are explained
below each block without marking each component independently unique.
`||` means exactly one; `|o`, zero or one; `o{`, zero or many.
Anchor tables repeated across blocks represent the same physical table.

## Identity and credentials

```mermaid
erDiagram
 USERS {
  uuid id PK
  varchar email UK
  varchar username UK
  varchar password
  boolean active
  boolean locked
  varchar lock_reason "NULL"
  boolean email_verified
  boolean onboarding_completed
  boolean password_set
  varchar phone_number "NULL"
  varchar preferred_language
  varchar timezone
  varchar bio "NULL"
  varchar cellar_visibility
 }
 SOCIAL_IDENTITIES {
  uuid id PK
  uuid user_id FK
  varchar provider
  varchar provider_subject
  varchar provider_email "NULL"
 }
 REFRESH_TOKENS {
  bigint id PK
  uuid user_id FK
  varchar token_hash
  timestamptz expires_at
  timestamptz revoked_at "NULL"
  varchar replaced_by_token_hash "NULL"
 }
 USER_ACTION_TOKENS {
  uuid id PK
  uuid user_id FK
  varchar token_type
  varchar token_hash UK
  timestamptz expires_at
  timestamptz used_at "NULL"
  varchar target_value "NULL"
 }
 USERS ||--o{ SOCIAL_IDENTITIES : user_id
 USERS ||--o{ REFRESH_TOKENS : user_id
 USERS ||--o{ USER_ACTION_TOKENS : user_id
```

[View the full “Identity and credentials” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-eaf8c8cab1af.svg)

All user references in this block use `ON DELETE CASCADE`. Social identity has composite uniqueness on `(provider, provider_subject)` and `(user_id, provider)`. Action tokens store `used_at`, not a status enum. V7 adds `target_value` for email changes. V57 widens `lock_reason` to 300 characters. Refresh stores a hash and replacement hash; the replacement reference is text, not a FK. V87 adds the public `bio` to `users` (up to 160 characters, optional) and `cellar_visibility` (`varchar(20) NOT NULL`, default PUBLIC, CHECK PUBLIC, FOLLOWERS or PRIVATE); see [Social and taste profile](#social-and-taste-profile-v87v89).

## Authorization

```mermaid
erDiagram
 USERS { uuid id PK }
 ROLES {
  uuid id PK
  varchar name UK
 }
 PERMISSIONS {
  uuid id PK
  varchar code UK
 }
 USER_ROLES {
  uuid user_id FK
  uuid role_id FK
 }
 ROLE_PERMISSIONS {
  uuid role_id PK,FK
  uuid permission_id PK,FK
 }
 USERS ||--o{ USER_ROLES : user_id
 ROLES ||--o{ USER_ROLES : role_id
 ROLES ||--o{ ROLE_PERMISSIONS : role_id
 PERMISSIONS ||--o{ ROLE_PERMISSIONS : permission_id
```

[View the full “Authorization” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-e4c9f095fc58.svg)

`role_permissions` has a composite PK. `user_roles` has a unique `(user_id, role_id)` index introduced in V15; it is not represented as a PK. All association FKs use CASCADE. Permission loading for authorities is described in [security](../architecture/security-and-authorization.md).

## Geography and catalog

```mermaid
erDiagram
 COUNTRIES {
  uuid id PK
  varchar code UK
  varchar name
 }
 REGIONS {
  uuid id PK
  uuid country_id FK
  varchar name
  integer average_altitude_m "NULL"
  integer altitude_min_m "NULL"
  integer altitude_max_m "NULL"
  integer altitude_typical_m "NULL"
  jsonb altitude_sources "NULL"
 }
 WINERIES {
  uuid id PK
  uuid country_id FK "NULL"
  uuid region_id FK "NULL"
  varchar name
  varchar slug UK "NULL"
  boolean is_active
 }
 WINES {
  uuid id PK
  uuid winery_id FK "NULL"
  uuid country_id FK "NULL"
  uuid region_id FK "NULL"
  uuid created_by FK "NULL"
  varchar name
  integer vintage "NULL"
  varchar wine_type
  jsonb grapes "NULL"
  jsonb grape_composition "NULL"
  integer vineyard_altitude_min_m "NULL"
  integer vineyard_altitude_max_m "NULL"
  boolean is_active
  numeric rating_average
  integer rating_count
 }
 WINE_CATALOG_SEARCH {
  uuid wine_id PK,FK
  tsvector search_vector
  text search_text
 }
 USERS { uuid id PK }
 COUNTRIES ||--o{ REGIONS : country_id
 COUNTRIES |o--o{ WINERIES : country_id
 REGIONS |o--o{ WINERIES : region_id
 WINERIES |o--o{ WINES : winery_id
 COUNTRIES |o--o{ WINES : country_id
 REGIONS |o--o{ WINES : region_id
 USERS |o--o{ WINES : created_by
 WINES ||--o| WINE_CATALOG_SEARCH : wine_id
```

[View the full “Geography and catalog” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-8970d414f527.svg)

`regions(name, country_id)` is unique. Deleting a country cascades to its regions; wine/winery geography, wine-to-winery, and wine-to-creator references become NULL. The read model cascades with its wine. The FK allows zero or one projection per wine; backfill and triggers maintain one row per wine during ordinary writes. `wine_type` and JSONB grapes are not catalog FKs. `grape_composition` (V108) is a JSON array of `{grape, percent}` with the same names and order as `grapes`; the wine's vineyard altitude requires both ends or neither, within 0–6000 m, with min ≤ max. In `regions`, `average_altitude_m` (V106) and `altitude_min_m`, `altitude_max_m`, `altitude_typical_m` (V110) accept 0–6000 m; the range requires both ends or neither, and the typical altitude lies between them. `altitude_sources` stores the range's sources.

## Community and cellar

```mermaid
erDiagram
 USERS { uuid id PK }
 WINES { uuid id PK }
 REVIEWS {
  uuid id PK
  uuid user_id FK
  uuid wine_id FK
  numeric rating
  integer vintage "NULL"
  integer likes_count
  integer helpful_count
  boolean is_verified
 }
 REVIEW_COMMENTS {
  uuid id PK
  uuid review_id FK
  uuid user_id FK
  text content
 }
 REVIEW_LIKES {
  uuid id PK
  uuid review_id FK
  uuid user_id FK
 }
 CELLAR_WINES {
  uuid id PK
  uuid user_id FK
  uuid wine_id FK
  integer rating "NULL"
  numeric rating_decimal "NULL"
  numeric purchase_price "NULL"
  text notes "NULL"
  integer vintage "NULL"
 }
 USERS ||--o{ REVIEWS : user_id
 WINES ||--o{ REVIEWS : wine_id
 REVIEWS ||--o{ REVIEW_COMMENTS : review_id
 USERS ||--o{ REVIEW_COMMENTS : user_id
 REVIEWS ||--o{ REVIEW_LIKES : review_id
 USERS ||--o{ REVIEW_LIKES : user_id
 USERS ||--o{ CELLAR_WINES : user_id
 WINES ||--o{ CELLAR_WINES : wine_id
```

[View the full “Community and cellar” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-9012f62031fb.svg)

All these FKs use CASCADE. Composite unique keys: review `(wine_id, user_id)`, like `(review_id, user_id)`, and cellar `(user_id, wine_id)`. Cellar rating is optional and review rating is required; both go from 0.1 to 5.0 with one decimal (the cellar one lives in `rating_decimal`, added by V71 in #455; the integer `rating` 1–5 is kept and written alongside it for the previous backend revision). Both tables keep an optional tasted `vintage` (V64) with a 1800–2100 CHECK. Counts and averages are derived data coordinated by use cases, not additional relationships.

## Events and registrations

```mermaid
erDiagram
 USERS { uuid id PK }
 EVENTS {
  uuid id PK
  uuid organizer_id FK
  varchar status
  boolean published_once
  timestamptz start_date
  timestamptz end_date
  integer max_attendees "NULL"
  integer current_attendees
  integer held_attendees
  varchar approval_mode
  integer max_tickets_per_registration
  integer registration_hold_minutes
  varchar timezone
  bigint schedule_version
  bigint version
 }
 EVENT_REGISTRATIONS {
  uuid id PK
  uuid event_id FK
  uuid user_id FK
  integer attendee_count
  jsonb companion_names
  varchar status
  varchar payment_status
  varchar payment_method "NULL"
  numeric total_amount "NULL"
  timestamptz expires_at "NULL"
  bigint version
  boolean externally_managed_payment
  bigint notification_version
  varchar notification_language
  uuid last_actor_id "NULL"
  timestamptz reminded_at "NULL"
  timestamptz reminded_soon_at "NULL"
 }
 USERS ||--o{ EVENTS : organizer_id
 EVENTS ||--o{ EVENT_REGISTRATIONS : event_id
 USERS ||--o{ EVENT_REGISTRATIONS : user_id
```

[View the full “Events and registrations” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-09b1a26a986f.svg)

All FKs use CASCADE. V8 replaces the original `(event_id, user_id)` PK with `id`. Partial unique index `uk_event_registrations_active_user` covers REQUESTED, AWAITING_PAYMENT, AWAITING_ATTENDEE_CONFIRMATION, CONFIRMED, and WAITLISTED. It permits terminal history for the same user/event. SQL `version` columns exist; workflow repositories use `PESSIMISTIC_WRITE`. Status and payment have independent CHECK constraints; see [state machines](domain-state-machines.md). V40 adds `events.timezone` and `last_actor_id`, without an FK; V44, `schedule_version`; V45 and V48, the `reminded_at` and `reminded_soon_at` reminders.

## Routes and stops

```mermaid
erDiagram
 USERS { uuid id PK }
 WINERIES { uuid id PK }
 WINE_ROUTES {
  uuid id PK
  uuid created_by FK
  varchar name
  varchar status
  varchar country "NULL"
  varchar region "NULL"
  float total_distance_km "NULL"
  jsonb recommended_wine_types "NULL"
 }
 WINE_ROUTE_STOPS {
  uuid id PK
  uuid wine_route_id FK
  varchar name
  integer stop_order
  numeric latitude "NULL"
  numeric longitude "NULL"
 }
 ROUTE_WINERIES {
  uuid route_id PK,FK
  uuid winery_id PK,FK
 }
 USERS ||--o{ WINE_ROUTES : created_by
 WINE_ROUTES ||--o{ WINE_ROUTE_STOPS : wine_route_id
 WINE_ROUTES ||--o{ ROUTE_WINERIES : route_id
 WINERIES ||--o{ ROUTE_WINERIES : winery_id
```

[View the full “Routes and stops” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-a8c49df0b8a7.svg)

All FKs use CASCADE. Route country and region are text, not geographic IDs. `wine_route_stops` has no winery FK: it represents a stop with its own data. `route_wineries` is a separate association with a composite PK; it does not replace stop order or attributes.

## Submissions and generated content

```mermaid
erDiagram
 USERS { uuid id PK }
 WINES { uuid id PK }
 WINERIES { uuid id PK }
 COUNTRIES { uuid id PK }
 REGIONS { uuid id PK }
 WINE_SUBMISSIONS {
  uuid id PK
  uuid submitted_by FK
  uuid reviewed_by FK "NULL"
  uuid matched_wine_id FK "NULL"
  uuid created_wine_id FK "NULL"
  uuid winery_id FK "NULL"
  uuid country_id FK "NULL"
  uuid region_id FK "NULL"
  varchar wine_name
  varchar winery_name
  jsonb proposed_grapes
  varchar status
  numeric review_confidence "NULL"
  varchar image_url "NULL"
  boolean image_quarantined
  timestamptz reviewed_at "NULL"
 }
 WINE_AI_PROFILES {
  uuid id PK
  uuid wine_id FK
  varchar language
  jsonb profile_json
 }
 WINE_COMPARISONS {
  uuid id PK
  uuid wine_a_id FK
  uuid wine_b_id FK
  varchar language
  jsonb comparison_json
 }
 WINE_CATALOG_SUGGESTIONS {
  uuid id PK
  uuid wine_id FK
  uuid reviewed_by FK "NULL"
  varchar field
  varchar proposed_value
  varchar confidence "NULL"
  varchar status
  jsonb sources
  jsonb proposed_composition "NULL"
  integer proposed_altitude_min_m "NULL"
  integer proposed_altitude_max_m "NULL"
  timestamptz created_at
  timestamptz reviewed_at "NULL"
 }
 USERS ||--o{ WINE_SUBMISSIONS : submitted_by
 USERS |o--o{ WINE_SUBMISSIONS : reviewed_by
 WINES |o--o{ WINE_SUBMISSIONS : matched_wine_id
 WINES |o--o{ WINE_SUBMISSIONS : created_wine_id
 WINERIES |o--o{ WINE_SUBMISSIONS : winery_id
 COUNTRIES |o--o{ WINE_SUBMISSIONS : country_id
 REGIONS |o--o{ WINE_SUBMISSIONS : region_id
 WINES ||--o{ WINE_AI_PROFILES : wine_id
 WINES ||--o{ WINE_COMPARISONS : wine_a_id
 WINES ||--o{ WINE_COMPARISONS : wine_b_id
 WINES ||--o{ WINE_CATALOG_SUGGESTIONS : wine_id
 USERS |o--o{ WINE_CATALOG_SUGGESTIONS : reviewed_by
```

[View the full “Submissions and generated content” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-3168879181ad.svg)

Submission author uses CASCADE; reviewer and resulting wines use SET NULL. V41 adds catalog country, region, and winery, also SET NULL, and `proposed_grapes`, the grapes missing from `grape_types`. Confidence accepts NULL or [0,1]. Profile is unique by `(wine_id, language)` and comparison by `(wine_a_id, wine_b_id, language)`; their FKs use CASCADE. The application canonicalizes the pair before persistence. Lease `owner_id` identifies the coordinated execution, not a user FK. A lease row contains neither the AI result nor image bytes. Catalog suggestions (V107, V109) cascade with their wine and set the reviewer to NULL; `field` accepts `GRAPES`, `REGION`, `COUNTRY` and `ALTITUDE`, `status` accepts `PENDING`, `APPROVED` and `REJECTED`, and at most one pending suggestion exists per `(wine_id, field)`. A suggestion never changes the catalog by itself.

### Coordination without a user relationship

`ai_generation_leases` has no FKs; its independence is represented in this table:

| Column | Type | Constraint |
|---|---|---|
| `lock_key` | varchar(255) | PK |
| `owner_id` | uuid | NOT NULL, execution identifier |
| `expires_at` | timestamptz | NOT NULL, expiration index |

## AI monetary reservations

```mermaid
erDiagram
    AI_SPENDING_WINDOWS ||--o{ AI_SPENDING_RESERVATION_WINDOWS : window_key
    AI_SPENDING_RESERVATIONS ||--|{ AI_SPENDING_RESERVATION_WINDOWS : reservation_id
    AI_SPENDING_WINDOWS {
        varchar window_key PK
        numeric reserved_usd
        numeric spent_usd
    }
    AI_SPENDING_RESERVATIONS {
        uuid id PK
        varchar model
        numeric maximum_usd
        numeric observed_usd
        varchar outcome
        timestamptz created_at
        timestamptz completed_at
    }
    AI_SPENDING_RESERVATION_WINDOWS {
        uuid reservation_id PK,FK
        varchar window_key PK,FK
    }
```

[View the full “AI monetary reservations” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-38f405abb9f8.svg)

V23 enforces nonnegative amounts and PENDING, UNKNOWN, or ACCOUNTED outcomes.
Monetary reservations are durable; capacity leases are temporary. No FKs
connect this ledger to users or catalog contents.

## Catalogs without business FKs

`wine_types`, `event_types`, and `event_statuses` have a UUID `id` PK, unique
`code`, `name_es`/`name_en` labels, `active`, and `sort_order`; statuses add
`is_terminal`. `grape_types` has an `id` PK, unique name, `name_es`, `category`,
and `is_active`. They are queried as reference data; business type/status
columns and JSONB grape lists do not reference them through FKs.

## Traceability

- V1: base tables, PK/FK, uniqueness, and deletion actions.
- V5–V7: social identities, action tokens, onboarding, and target email.
- V8–V9: registrations, capacity constraints, and event location.
- V10–V11: submissions, reviewer, quarantine, and statuses.
- V12–V13: canonical languages, comparisons, and leases.
- V14–V16: read model, search indexes, and statistics.
- V17–V18: session versions and durable external effects.
- V19–V20: catalog revision and public support receipts.
- V21–V22: versioned terms acceptance and event publication history.
- V23: AI spending reservations.
- V24–V26: community reports, account blocks, closed-case retention, and publication decisions.
- V27: managed image inventory and budgets.
- V28: private user phone number.
- V29–V38: online payments, provider-managed registrations, attendee index, registration notifications, return channels, and reconciliation wake triggers.
- V39: user preferred language and time zone.
- V40: event time zone and the acting user of registration changes.
- V41: catalog references (country, region, winery) and proposed grapes on submissions.
- V42–V43: notification preferences, marketing consent history, and email suppressions.
- V44: event schedule version and cancellation notices.
- V45, V48: registration reminders.
- V46–V47, V51: push devices, deduplicated sends, receipt tickets, and the per-category index.
- V49: organizer push digests.
- V50: the user's nearby event area.
- V52: taste affinities by grape and type.
- V53: reason code of publication decisions.
- V54–V55: moderation and like digest cursors.
- V56: terms-update email cursor.
- V57: suspension reason up to 300 characters.
- V58: payment account reconnect notice.
- V59: per-type push switches, their history, and daily delivery outcomes.
- V60: staff announcements.
- V61: inactive-wine index for the staff listing.
- V62: password chosen by its owner.
- V63: rejected refunds.
- V64: tasted vintage on reviews and cellar.
- V65: device push channels, device retention, and outbox wake-up notice.
- V66: activity signals and the REMINDERS category.
- V67: engagement engine and user time zone index.
- V68: one-time reset of `push_devices.last_seen_at`.
- V69: minimum app version per platform and its change history.
- V70: points, awards, movements, and the label scan record.
- V71: cellar rating with one decimal.
- V72–V73: sign-in lockout and account security events.
- V74–V77: configurable commission, terms 2026-10-29, unused roles removed, and payment history kept on account deletion.
- V78, V80–V81: social media agent (wine days, pillars, posts, media and bilingual copy); see [Social media marketing](../../modules/marketing/README.md#data).
- V79: announcement delivery stats and the announcement of each push receipt.
- V82: per-network publications, daily metrics, connected accounts with encrypted tokens, pillar auto-approval and publishing record.
- V83: pillars that can be switched off.
- V84: six refined pillars and `HUMOR` inactive.
- V85: trigram indexes on inactive wine and winery names for the staff typo-tolerant search.
- V86: filtered search read models (`wine_catalog_filter_search`, `wine_grape_search`, `wine_grape_keys`) maintained by triggers.
- V87–V89: follows, public bio, cellar visibility, taste quiz, and manual palate adjustments.
- V90–V93: accent-insensitive catalog search, label image embeddings, scan feedback, crowd-confirmed barcodes, and catalog quality reports.
- V94: plain-language pillar briefs (data only).
- V95: Madagascar named instead of its imported ISO code (data only).
- V96: wine rating aggregates recomputed from approved reviews (data only).
- V97: `(user_id, updated_at)` indexes on reviews and cellar for the on-demand taste affinity refresh.
- V98: organizer note as a reason code on registrations.
- V99: optional detail of a social post rejection.
- V100: priced-wine index and ranking page indexes ending in `id`.
- V101: wine submission decision reason stored as a code (`review_reason_code`).
- V102: partial winery founding-year indexes for the admin sort.
- V103: wine rating aggregates V96 did not select recomputed (data only).
- V104: name indexes for a withdrawn search order; V105 drops them (no net schema change).
- V106: average vineyard altitude per region (`average_altitude_m`), seeded for regions with a cited average.
- V107: AI catalog suggestions (`wine_catalog_suggestions`) for missing grapes, region or country, subject to review.
- V108: grape composition with shares (`grape_composition`) and the wine's vineyard altitude range.
- V109: verified suggestions with sources (`sources`), proposed composition and altitude, and the `ALTITUDE` field; drops pending suggestions without a source.
- V110: vineyard altitude range per region (lowest, highest, typical and sources).
- V111: reviewed altitude ranges for 425 regions, applied by production region id (data only).

Sources: `backend/src/main/resources/db/migration/`. SQL indexes and budgets
are covered in [query performance](../data/query-performance.md). Code dependency
direction is documented in the [domain UML](domain-class-model.md) and
[system map](system-map.md).

## Session and external-effect control

```mermaid
erDiagram
    USERS {
        uuid id PK
        bigint session_version
        bigint revision
    }
    REFRESH_TOKENS {
        uuid user_id FK
        bigint session_version
    }
    WINES {
        uuid id PK
        bigint revision
    }
    EXTERNAL_EFFECTS {
        uuid id PK
        varchar kind
        varchar deduplication_key UK
        jsonb payload
        integer attempts
        timestamptz next_attempt_at
        varchar last_error_type
        timestamptz created_at
    }
    USERS ||--o{ REFRESH_TOKENS : sessions
```

[View the full “Session and external-effect control” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-1f72df54a46a.svg)

EXTERNAL_EFFECTS has no FK to the business resource: it must survive deletion to clean up external references.

## Public support receipts (V20)

```mermaid
erDiagram
 SUPPORT_REQUEST_RECEIPTS {
  uuid id PK
  varchar content_hash
  timestamptz created_at
 }
 EXTERNAL_EFFECTS {
  uuid id PK
  varchar kind
  varchar deduplication_key UK
  timestamptz created_at
 }
```

[View the full “Public support receipts (V20)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-a9b32279674a.svg)

`support_request_receipts` has no FK: visitors without an account can contact support. It keeps only the request UUID, the 64-character SHA-256 `content_hash` and `created_at`, indexed for the 30-day expiry; never a name, an email or the message. The message travels as an `external_effects` job keyed `support:<UUID>`, a logical key rather than an FK, so delivery can delete the job while the receipt keeps deduplicating. V20 also adds the partial index `idx_support_outbox_expiry` on `external_effects(created_at) WHERE kind = 'SUPPORT_REQUEST'`. See [public support enquiries](../data/database-model.md#public-support-enquiries).

## Contractual evidence

V21 adds `legal_documents` and `user_legal_acceptances`. The relation to
`users` removes evidence upon permanent account erasure. A composite FK binds
acceptance to exact version, revision, language and hash; the account/type/revision
key prevents duplicates. Historical acceptance is never inferred.

[ER diagram, indexes, triggers and revision semantics](../../modules/legal/architecture.md#relational-model).

## Community and private evidence (V24)

```mermaid
erDiagram
 USERS ||--o{ USER_BLOCKS : blocker
 USERS ||--o{ USER_BLOCKS : blocked
 USERS |o--o{ COMMUNITY_REPORTS : reporter_author_reviewer
 USERS |o--o{ COMMUNITY_REPORT_ACTIONS : reviewer
 COMMUNITY_REPORTS ||--o{ COMMUNITY_REPORT_ACTIONS : history
 USER_BLOCKS {
  uuid id PK
  uuid blocker_id FK
  uuid blocked_id FK
  timestamptz created_at
 }
 COMMUNITY_REPORTS {
  uuid id PK
  uuid reporter_id FK "NULL"
  varchar target_type
  uuid target_id
  uuid author_id FK "NULL"
  varchar reason
  varchar description
  varchar excerpt
  varchar status
  uuid reviewer_id FK "NULL"
  varchar decision "NULL"
  timestamptz created_at
  timestamptz updated_at
 }
 COMMUNITY_REPORT_ACTIONS {
  bigint id PK
  uuid report_id FK
  uuid reviewer_id FK "NULL"
  varchar status
  varchar decision "NULL"
  timestamptz created_at
 }
```

[View the full “Community and private evidence (V24)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-7599bd3b8e12.svg)

Block pairs are unique and cannot reference the same account twice. Partial report uniqueness covers `(reporter_id, target_type, target_id)` in OPEN/IN_REVIEW. `target_id` is polymorphic, without an FK: deleting content does not delete case evidence. The three optional user-to-report relations represent distinct FKs with ON DELETE SET NULL; blocks use CASCADE.

## Publication decisions (V26)

```mermaid
erDiagram
 USERS |o--o{ REVIEW_PUBLICATION_DECISIONS : reviewer
 REVIEW_PUBLICATION_DECISIONS {
  bigint id PK
  varchar target_type
  uuid target_id
  uuid reviewer_id FK "NULL"
  varchar status
  varchar reason
  varchar reason_code "NULL"
  timestamptz content_revision
  timestamptz created_at
 }
```

[View the full “Publication decisions (V26)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-63c344d89ff6.svg)

`target_type/target_id` identifies a review or comment without a FK so decisions survive content deletion. Hourly purging removes decisions after 90 days; current states live in `reviews.publication_status` and `review_comments.publication_status`. V53 adds an optional `reason_code`, with a CHECK of OFFENSIVE, SPAM, OFF_TOPIC, PERSONAL_DATA, or OTHER.

## Image inventory and budgets (V27)

```mermaid
erDiagram
    STORAGE_OPERATION_BUDGETS {
        varchar scope PK
        varchar period PK
        bigint operations
        bigint bytes_reserved
    }
    MANAGED_COVER_IMAGES {
        uuid id PK
        uuid owner_id
        boolean ready
        varchar storage_provider
        varchar kind
        varchar image_url UK
        timestamptz created_at
    }
    R2_AVATAR_INVENTORY {
        varchar image_url PK
        uuid owner_id
        timestamptz created_at
    }
```

[View the full “Image inventory and budgets (V27)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-d0ebb4f60963.svg)

These tables define no foreign keys to users/events/routes. Adapters recheck
owners and URLs to preserve durable cleanup after cascades or rollback.
Keys/constraints/indexes come from `V27__managed_image_storage.sql`.
[Inventory and budgets](../data/database-model.md#image-inventory-and-budgets-v27).

## Online payments (V29–V38)

```mermaid
erDiagram
    USERS { uuid id PK }
    EVENTS { uuid id PK }
    EVENT_REGISTRATIONS { uuid id PK }
    PAYMENT_ACCOUNTS {
        uuid owner_id PK
        varchar provider PK
        varchar environment PK
        varchar seller_id "NULL"
        text access_token_ciphertext "NULL"
        timestamptz expires_at "NULL"
        boolean reconnect_required
        timestamptz reconnect_notified_for "NULL"
    }
    PAYMENT_CONNECTION_ATTEMPTS {
        uuid owner_id PK
        varchar environment PK
        varchar state_hash UK
        timestamptz expires_at
        boolean return_to_app
    }
    PAYMENT_CHECKOUT_ATTEMPTS {
        uuid id PK
        uuid registration_id FK
        uuid event_id FK
        uuid buyer_id FK
        uuid organizer_id FK
        varchar environment
        numeric total_amount
        numeric commission_amount
        integer commission_basis_points
        varchar commission_policy
        varchar status
        varchar provider_reference "NULL"
        boolean return_to_app
    }
    PAYMENT_RECONCILIATION_JOBS {
        uuid attempt_id PK
        timestamptz next_check_at
        integer failures
    }
    PAYMENT_OBSERVATIONS {
        varchar payment_id PK
        uuid attempt_id FK
        numeric amount
        numeric refunded_amount
        varchar status
        boolean credited
        boolean needs_review
    }
    PAYMENT_REFUND_INTENTS {
        uuid id PK
        uuid attempt_id FK
        varchar payment_id UK
        numeric amount
        varchar status
        varchar rejection_reason "NULL"
        int rejections
    }
    USERS ||--o{ PAYMENT_ACCOUNTS : owner_id
    USERS ||--o{ PAYMENT_CONNECTION_ATTEMPTS : owner_id
    EVENT_REGISTRATIONS ||--o{ PAYMENT_CHECKOUT_ATTEMPTS : registration_id
    EVENTS ||--o{ PAYMENT_CHECKOUT_ATTEMPTS : event_id
    USERS ||--o{ PAYMENT_CHECKOUT_ATTEMPTS : buyer_id
    PAYMENT_CHECKOUT_ATTEMPTS ||--o| PAYMENT_RECONCILIATION_JOBS : attempt_id
    PAYMENT_CHECKOUT_ATTEMPTS ||--o{ PAYMENT_OBSERVATIONS : attempt_id
    PAYMENT_CHECKOUT_ATTEMPTS ||--o{ PAYMENT_REFUND_INTENTS : attempt_id
    PAYMENT_OBSERVATIONS ||--o| PAYMENT_REFUND_INTENTS : payment_id
```

[View the full “Online payments (V29–V38)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-5a97fb37e649.svg)

Only the `users` FKs of accounts and connection attempts cascade; checkout
attempts, observations and refund intents keep financial history without
cascade. `(registration_id, provider, environment)` and
`(provider, environment, provider_reference)` are unique on checkout attempts;
`idx_payment_one_credit` allows one credited observation per attempt.
`environment` is `SANDBOX` or `LIVE_PILOT` (V33). V58 adds
`reconnect_notified_for` and V63, the REJECTED status with `rejection_reason` and
`rejections`. Keys/constraints/indexes come from `V29`–`V38`, `V58`, and `V63`. [Payment data](../data/database-model.md).

## Notifications and push (V42–V68)

### Preferences, consent, and suppressions (V42–V43)

```mermaid
erDiagram
 USERS { uuid id PK }
 NOTIFICATION_PREFERENCES {
  uuid user_id PK,FK
  varchar category PK
  varchar channel PK
  boolean enabled
  timestamptz updated_at
 }
 MARKETING_CONSENT_EVENTS {
  uuid id PK
  uuid user_id FK
  boolean granted
  varchar source
  timestamptz occurred_at
 }
 EMAIL_SUPPRESSIONS {
  char address_hash PK
  varchar reason
  timestamptz suppressed_at
  timestamptz last_event_at
 }
 USERS ||--o{ NOTIFICATION_PREFERENCES : user_id
 USERS ||--o{ MARKETING_CONSENT_EVENTS : user_id
```

[View the full “Preferences, consent, and suppressions (V42–V43)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-9b8441edb199.svg)

User FKs use CASCADE. `notification_preferences` has a composite `(user_id, category, channel)` PK; the category CHECK accepts EVENTS_NEARBY, COMMUNITY, RECOMMENDATIONS, NEWSLETTER and, since V66, REMINDERS; the channel CHECK accepts EMAIL or PUSH. A missing row means the default value. `marketing_consent_events` is insert-only: a trigger rejects UPDATE; `source` accepts WEB, MOBILE, or EMAIL_UNSUBSCRIBE. `email_suppressions` has no FK: `address_hash` is the SHA-256 of the normalized address and `reason` accepts HARD_BOUNCE or COMPLAINT.

### Push devices and delivery (V46–V68)

```mermaid
erDiagram
 USERS { uuid id PK }
 PUSH_DEVICES {
  varchar token PK
  uuid user_id FK
  varchar platform
  varchar locale
  boolean channels
  timestamptz created_at
  timestamptz last_seen_at
 }
 PUSH_SENDS {
  varchar dedupe_key PK
  uuid user_id PK,FK
  varchar category
  boolean capped
  timestamptz sent_at
 }
 PUSH_RECEIPTS {
  varchar ticket_id PK
  varchar token
  varchar notification_type "NULL"
  timestamptz created_at
 }
 PUSH_OPENS {
  uuid user_id PK,FK
  varchar ref PK
  varchar type
  timestamptz opened_at
 }
 PUSH_DELIVERY_OUTCOMES {
  date day PK
  varchar notification_type PK
  varchar outcome PK
  bigint count
 }
 USERS ||--o{ PUSH_DEVICES : user_id
 USERS ||--o{ PUSH_SENDS : user_id
 USERS ||--o{ PUSH_OPENS : user_id
```

[View the full “Push devices and delivery (V46–V68)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-5be85e9231b7.svg)

User FKs use CASCADE. `platform` accepts IOS or ANDROID and `locale`, es or en. Composite PKs: send `(dedupe_key, user_id)`, open `(user_id, ref)`, and daily outcome `(day, notification_type, outcome)`. `push_receipts.token` is text, without a device FK; V59 adds its optional `notification_type`. V51 indexes `push_sends(user_id, category, sent_at)`. V65 adds `channels` and the `last_seen_at` index used by the 120-day retention; V68 resets `last_seen_at` once. `push_delivery_outcomes` counts per type, outcome, and UTC day, without FKs.

### Per-type push switches (V59)

```mermaid
erDiagram
 USERS { uuid id PK }
 PUSH_TYPE_SWITCHES {
  varchar notification_type PK
  boolean enabled
  timestamptz updated_at
  uuid updated_by FK "NULL"
 }
 PUSH_TYPE_SWITCH_CHANGES {
  bigint id PK
  varchar notification_type
  boolean previous_enabled
  boolean enabled
  uuid changed_by FK "NULL"
  varchar changed_by_email
  timestamptz changed_at
 }
 USERS |o--o{ PUSH_TYPE_SWITCHES : updated_by
 USERS |o--o{ PUSH_TYPE_SWITCH_CHANGES : changed_by
```

[View the full “Per-type push switches (V59)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-87268c486537.svg)

Both user FKs use SET NULL. A type without a `push_type_switches` row is on. `push_type_switch_changes` is the change history: `notification_type` is text without a switch FK, and `changed_by_email` keeps the author after account deletion.

### Announcements and digests (V49, V56, V60)

```mermaid
erDiagram
 USERS { uuid id PK }
 EVENTS { uuid id PK }
 ORGANIZER_PUSH_DIGESTS {
  uuid event_id PK,FK
  uuid organizer_id FK
  integer confirmed
  integer requested
  integer cancelled
  timestamptz due_at
 }
 ANNOUNCEMENTS {
  uuid id PK
  varchar kind
  boolean test
  boolean send_email
  boolean send_push
  varchar audience_language "NULL"
  uuid audience_region_id "NULL"
  uuid audience_country_id "NULL"
  varchar audience_role "NULL"
  varchar destination
  varchar es_title "NULL"
  text es_body "NULL"
  varchar en_title "NULL"
  text en_body "NULL"
  integer recipients
  uuid sent_by FK "NULL"
  varchar sent_by_email
  timestamptz created_at
  uuid last_user_id "NULL"
  timestamptz completed_at "NULL"
 }
 LEGAL_TERMS_ANNOUNCEMENTS {
  varchar acceptance_revision PK
  uuid last_user_id "NULL"
  timestamptz started_at
  timestamptz completed_at "NULL"
 }
 EVENTS ||--o| ORGANIZER_PUSH_DIGESTS : event_id
 USERS ||--o{ ORGANIZER_PUSH_DIGESTS : organizer_id
 USERS |o--o{ ANNOUNCEMENTS : sent_by
```

[View the full “Announcements and digests (V49, V56, V60)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-3a7ecdb819d5.svg)

`organizer_push_digests` has CASCADE FKs to event and organizer, counters with a nonnegative CHECK, and is deleted once sent. `announcements` records each staff send and is the cursor of its batched delivery (`last_user_id`, `completed_at`): `kind` accepts NEWS or SERVICE, and a CHECK requires at least one channel and at least one title. `audience_region_id` and `audience_country_id` have no FK; `sent_by` uses SET NULL and `sent_by_email` keeps the author. `legal_terms_announcements` has no FKs: one row per acceptance revision keeps the cursor of the terms-update email.

### Announcement delivery stats (V79)

```mermaid
erDiagram
 ANNOUNCEMENTS { uuid id PK }
 ANNOUNCEMENT_DELIVERY_STATS {
  uuid announcement_id PK,FK
  bigint emails_sent
  bigint emails_failed
  bigint pushes_sent
  bigint pushes_failed
  bigint pushes_opened
 }
 PUSH_RECEIPTS {
  varchar ticket_id PK
  varchar token
  varchar notification_type "NULL"
  uuid announcement_id "NULL"
  timestamptz created_at
 }
 ANNOUNCEMENTS ||--o| ANNOUNCEMENT_DELIVERY_STATS : announcement_id
```

[View the full “Announcement delivery stats (V79)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-3b8a456da8f7.svg)

`announcement_delivery_stats` keeps one row of counters per announcement, created by its first count; every counter is `bigint NOT NULL DEFAULT 0` and changes by an atomic increment. Its PK is also the FK to `announcements` with CASCADE. Announcements sent before V79 have no row, which reads as zero. V79 also adds `push_receipts.announcement_id` without an FK, so an undelivered receipt read later counts against its announcement; other tickets have none.

## Nearby event areas (V50)

```mermaid
erDiagram
 USERS { uuid id PK }
 REGIONS { uuid id PK }
 USER_EVENT_AREAS {
  uuid user_id PK,FK
  uuid region_id FK "NULL"
  numeric latitude "NULL"
  numeric longitude "NULL"
  timestamptz updated_at
 }
 USERS ||--o| USER_EVENT_AREAS : user_id
 REGIONS |o--o{ USER_EVENT_AREAS : region_id
```

[View the full “Nearby event areas (V50)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-0d07022dfb95.svg)

Both FKs use CASCADE. A CHECK requires a region or coordinates, never both; coordinates are `numeric(4,1)`, rounded to 0.1°, with range CHECKs. Partial indexes cover `region_id` and the location.

## Engagement and activity (V52, V66–V67)

```mermaid
erDiagram
 USERS {
  uuid id PK
  varchar timezone
 }
 USER_TASTE_AFFINITIES {
  uuid user_id PK,FK
  varchar kind PK
  varchar value PK
  varchar label
  numeric score
  integer rated_wines
  timestamptz computed_at
 }
 CONTENT_VIEWS {
  uuid user_id PK,FK
  varchar kind PK
  uuid entity_id PK
  date view_day PK
  integer views
  timestamptz last_viewed_at
 }
 USER_ACTIVITY {
  uuid user_id PK,FK
  timestamptz last_active_at
 }
 APP_OPENS {
  uuid user_id PK,FK
  timestamptz opened_at PK
 }
 ENGAGEMENT_PLANNING {
  uuid user_id PK,FK
  timestamptz planned_at
 }
 ENGAGEMENT_SENDS {
  uuid user_id PK,FK
  varchar dedupe_key PK
  varchar notification_type
  varchar content_ref "NULL"
  timestamptz sent_at
  boolean holdout
 }
 ENGAGEMENT_PLANNER_LEASE {
  varchar name PK
  varchar holder "NULL"
  timestamptz lease_until
 }
 USERS ||--o{ USER_TASTE_AFFINITIES : user_id
 USERS ||--o{ CONTENT_VIEWS : user_id
 USERS ||--o| USER_ACTIVITY : user_id
 USERS ||--o{ APP_OPENS : user_id
 USERS ||--o| ENGAGEMENT_PLANNING : user_id
 USERS ||--o{ ENGAGEMENT_SENDS : user_id
```

[View the full “Engagement and activity (V52, V66–V67)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-87a111131e72.svg)

All user FKs use CASCADE. `user_taste_affinities` has a `(user_id, kind, value)` PK, `kind` GRAPE or TYPE, `score` between 0 and 5, and positive `rated_wines`. `content_views` has a `(user_id, kind, entity_id, view_day)` PK; `kind` accepts WINE, ROUTE, EVENT, or WINERY and `entity_id` is polymorphic, without an FK. `app_opens` has a `(user_id, opened_at)` PK and `engagement_sends`, `(user_id, dedupe_key)`. `engagement_planner_lease` has no FKs: its single `planner` row coordinates the planner across instances. V67 adds `idx_users_timezone_id (timezone, id)`.

## Digest cursors (V54–V55)

```mermaid
erDiagram
 MODERATION_DIGEST_CURSOR {
  smallint id PK
  timestamptz covered_until
 }
 REVIEW_LIKE_SUMMARY_CURSOR {
  varchar cadence PK
  timestamptz covered_until
 }
```

[View the full “Digest cursors (V54–V55)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-8501fce73e74.svg)

No FKs; the migration inserts the initial rows. `moderation_digest_cursor` has a single row (CHECK `id = 1`); `review_like_summary_cursor`, one per DAILY or WEEKLY `cadence`.

## Minimum app versions (V69)

```mermaid
erDiagram
 USERS { uuid id PK }
 APP_MINIMUM_VERSIONS {
  varchar platform PK
  varchar minimum_version "NULL"
  timestamptz updated_at "NULL"
  uuid updated_by FK "NULL"
 }
 APP_MINIMUM_VERSION_CHANGES {
  bigint id PK
  varchar platform
  varchar previous_minimum_version "NULL"
  varchar minimum_version "NULL"
  uuid changed_by FK "NULL"
  varchar changed_by_email
  timestamptz changed_at
 }
 USERS |o--o{ APP_MINIMUM_VERSIONS : updated_by
 USERS |o--o{ APP_MINIMUM_VERSION_CHANGES : changed_by
```

[View the full “Minimum app versions (V69)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-0cc49c7565e6.svg)

Both user FKs use SET NULL. `platform` accepts IOS or ANDROID. A platform without a row, or with a NULL `minimum_version`, has no minimum; the row is created on the first change. A CHECK limits `minimum_version` to `major.minor.patch`, with one to four digits per part. `app_minimum_version_changes` is the change history: `platform` is text without an FK to the current row, and `changed_by_email` keeps the author after the account is deleted. Indexes: `app_minimum_version_changes(changed_at DESC)` and the partial ones on `updated_by` and `changed_by`.

## Points and seals (V70)

```mermaid
erDiagram
 USERS { uuid id PK }
 USER_POINTS {
  uuid user_id PK,FK
  integer points
  varchar current_tier
  varchar highest_tier_reached
  varchar highest_tier_celebrated
  boolean welcome_seen
  timestamptz updated_at
 }
 USER_POINT_AWARDS {
  uuid user_id FK
  varchar source
  varchar source_key
  integer points
  varchar subject_type "NULL"
  uuid subject_id "NULL"
  boolean active
  timestamptz awarded_at
  timestamptz revoked_at "NULL"
 }
 USER_POINT_MOVEMENTS {
  uuid id PK
  uuid user_id FK
  varchar source
  varchar source_key
  integer points
  varchar subject_type "NULL"
  uuid subject_id "NULL"
  timestamptz created_at
 }
 USERS ||--o| USER_POINTS : user_id
 USERS ||--o{ USER_POINT_AWARDS : user_id
 USERS ||--o{ USER_POINT_MOVEMENTS : user_id
```

[View the full “Points and seals (V70)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-1a9599b88f1a.svg)

The three tables belong to the gamification module and cascade with the user, so permanent account deletion removes the person's points. `user_points` is the person's state: `points` (CHECK `>= 0`), the current, highest reached and highest celebrated tiers (`BROTE` by default) and whether the welcome card was seen. `user_point_awards` has no PK: the unique constraint `(user_id, source, source_key)` grants each award once (CHECK `points > 0`), and a revocation sets `active = false` and `revoked_at`. `user_point_movements` is the signed entry log (CHECK `points <> 0`; revocations are negative entries), indexed on `(user_id, created_at DESC)`. `subject_type` and `subject_id` name the wine or event that earned the points, without an FK. V70 backfills awards and movements from existing data. See [points and seals](../../modules/gamification/README.md).

## Label scanning (V70, V91–V93)

```mermaid
erDiagram
 USERS { uuid id PK }
 WINES { uuid id PK }
 WINE_LABEL_SCANS {
  uuid id PK
  uuid user_id FK
  uuid wine_id FK "NULL"
  varchar outcome
  timestamptz scanned_at
  varchar barcode "NULL"
  varchar feedback "NULL"
  uuid feedback_wine_id FK "NULL"
  timestamptz feedback_at "NULL"
 }
 WINE_BARCODE_CONFIRMATIONS {
  varchar barcode PK
  uuid user_id PK,FK
  uuid wine_id FK
  timestamptz confirmed_at
 }
 WINE_IMAGE_EMBEDDINGS {
  uuid wine_id PK,FK
  text image_url
  varchar model
  smallint dimensions
  real scale
  bytea embedding
  timestamptz embedded_at
 }
 USERS ||--o{ WINE_LABEL_SCANS : user_id
 WINES |o--o{ WINE_LABEL_SCANS : wine_id
 WINES |o--o{ WINE_LABEL_SCANS : feedback_wine_id
 USERS ||--o{ WINE_BARCODE_CONFIRMATIONS : user_id
 WINES ||--o{ WINE_BARCODE_CONFIRMATIONS : wine_id
 WINES ||--o| WINE_IMAGE_EMBEDDINGS : wine_id
```

[View the full “Label scanning (V70, V91–V93)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-71a6073c1b1e.svg)

`wine_label_scans` (V70) records each member's scan: `user_id` cascades, `wine_id` (the matched wine) uses SET NULL, and `outcome` is the application's EXACT_MATCH, POSSIBLE_MATCHES or NO_MATCH, without a CHECK; indexes cover `(user_id, scanned_at DESC)` and the partial `wine_id`. V92 adds the barcode read with the scan and the member's latest verdict: `feedback` (CHECK CONFIRMED, CORRECTED or NOT_IN_CATALOG), `feedback_wine_id` (SET NULL, indexed) and `feedback_at`. `wine_barcode_confirmations` (V92) keeps one confirmation per member and barcode (PK `(barcode, user_id)`, the latest wins), with both FKs in CASCADE and indexes on `wine_id` and `user_id`. `wine_image_embeddings` (V91) holds one quantized image embedding per wine whose label Vinnot hosts (CASCADE; a CHECK requires `dimensions > 0` and an `embedding` of exactly `dimensions` bytes). V93 lets `community_reports` target a `WINE` with the `CATALOG_QUALITY` reason, a NULL `reporter_id` and the new `related_target_id` (the wine the member picked, without an FK); the partial unique index `community_report_open_catalog_pair` allows one open report per wine pair in either direction. See [label scanning](../data/database-model.md#label-scanning-v90v93).

## Account security (V72–V73)

```mermaid
erDiagram
 USERS {
  uuid id PK
  integer failed_login_attempts
  timestamptz login_locked_until "NULL"
 }
 SECURITY_EVENTS {
  bigint id PK
  uuid user_id FK "NULL"
  varchar event_type
  varchar ip_address "NULL"
  varchar user_agent "NULL"
  timestamptz created_at
 }
 USERS |o--o{ SECURITY_EVENTS : user_id
```

[View the full “Account security (V72–V73)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-942854f2ecd6.svg)

V72 adds the temporary sign-in lockout to `users`: `failed_login_attempts` (`NOT NULL`, default 0, CHECK `>= 0`) and the optional `login_locked_until`. `security_events` (V73) is the account security audit: `user_id` uses SET NULL (a failed sign-in for an unknown identifier has none), `event_type` has a CHECK over twelve types, and `ip_address` (45) and `user_agent` (256) are optional. Indexes cover `(user_id, created_at)` and `created_at` for the daily purge of rows older than 180 days. See [`security_events`](../data/database-model.md#security_events-v73).

## Social media agent (V78, V80–V81, V94, V99)

```mermaid
erDiagram
 USERS { uuid id PK }
 WINE_DAYS {
  varchar code PK
  varchar name_es
  varchar name_en
  varchar kind
  varchar date_rule
  smallint priority
  char country_code "NULL"
 }
 CONTENT_PILLARS {
  varchar code PK
  varchar name_es
  varchar name_en
  smallint weight
  text brief
  text brief_en
  smallint sort_order UK
  boolean auto_approve
  boolean active
 }
 SOCIAL_POSTS {
  uuid id PK
  varchar status
  timestamptz scheduled_for UK
  varchar language
  varchar pillar_code FK
  varchar wine_day_code FK "NULL"
  jsonb copy "NULL"
  jsonb generation "NULL"
  jsonb media "NULL"
  jsonb publishing "NULL"
  uuid reviewed_by FK "NULL"
  timestamptz reviewed_at "NULL"
  text review_reason "NULL"
  text review_reason_detail "NULL"
  uuid edited_by FK "NULL"
  timestamptz created_at
  timestamptz updated_at
 }
 CONTENT_PILLARS ||--o{ SOCIAL_POSTS : pillar_code
 WINE_DAYS |o--o{ SOCIAL_POSTS : wine_day_code
 USERS |o--o{ SOCIAL_POSTS : reviewed_by
 USERS |o--o{ SOCIAL_POSTS : edited_by
```

[View the full “Social media agent (V78, V80–V81, V94, V99)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-b47bf77e6d75.svg)

The marketing module owns these tables. `wine_days` is the wine-day calendar seeded by V78: `kind` has a CHECK (GRAPE, STYLE, PROFESSION, NATIONAL, GENERIC), `priority` goes from 1 to 3 and `date_rule` resolves each year's date. `content_pillars` holds the post themes: `weight` has a CHECK `>= 1`, `sort_order` is unique, V81 adds `brief_en` (`NOT NULL` after its backfill) and V94 rewrites both briefs in plain language (data only). `social_posts` has one row per slot (`scheduled_for` is unique) and a CHECK on `status` (DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, SCHEDULED, PUBLISHED, FAILED). The pillar and wine-day FKs have no deletion action; `reviewed_by` and `edited_by` use SET NULL. V80 adds `media`, V81 stores the Spanish and English copy in `copy` (since then `language` is unused) and V82 adds `publishing`. Since V99 a rejection stores a preset code in `review_reason` and, only for OTHER, an optional detail of up to 500 characters (checked by the application) in `review_reason_detail`; earlier rejections keep their typed text in `review_reason`. Indexes cover `(status, scheduled_for)`, `pillar_code`, `wine_day_code`, `reviewed_by` and `edited_by`. See [social media marketing](../../modules/marketing/README.md#data).

## Social publishing (V82–V84)

```mermaid
erDiagram
 SOCIAL_POSTS {
  uuid id PK
  varchar status
  varchar pillar_code FK
  jsonb publishing "NULL"
 }
 CONTENT_PILLARS {
  varchar code PK
  smallint weight
  boolean auto_approve
  boolean active
 }
 SOCIAL_PUBLICATIONS {
  uuid id PK
  uuid post_id FK
  varchar network
  varchar status
  varchar external_id "NULL"
  text permalink "NULL"
  int attempts
  varchar error "NULL"
  timestamptz created_at
  timestamptz updated_at
  timestamptz published_at "NULL"
 }
 SOCIAL_POST_METRICS {
  uuid publication_id PK
  date captured_on PK
  bigint views "NULL"
  bigint reach "NULL"
  bigint likes "NULL"
  bigint comments "NULL"
  bigint saves "NULL"
  bigint shares "NULL"
  bigint follows "NULL"
  timestamptz captured_at
 }
 SOCIAL_ACCOUNTS {
  varchar network PK
  varchar account_id
  varchar display_name "NULL"
  text access_token_ciphertext
  text refresh_token_ciphertext "NULL"
  timestamptz access_expires_at "NULL"
  timestamptz refresh_expires_at "NULL"
  varchar status
  varchar last_error "NULL"
  uuid connected_by "NULL"
  timestamptz connected_at
  timestamptz updated_at
  timestamptz refresh_claimed_until "NULL"
 }
 CONTENT_PILLARS ||--o{ SOCIAL_POSTS : pillar_code
 SOCIAL_POSTS ||--o{ SOCIAL_PUBLICATIONS : post_id
 SOCIAL_PUBLICATIONS ||--o{ SOCIAL_POST_METRICS : publication_id
```

[View the full “Social publishing (V82–V84)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-5fdf7a8bfdbf.svg)

The foreign keys `social_publications.post_id` and `social_post_metrics.publication_id` are `ON DELETE CASCADE`. `social_publications` has one row per post and network (UNIQUE `post_id, network`, which also indexes the foreign key) and indexes on `status` and `published_at`; CHECKs on `network` (INSTAGRAM, FACEBOOK, THREADS, TIKTOK) and `status` (QUEUED, PUBLISHING, PUBLISHED, DRAFT_SENT, FAILED). `social_post_metrics` keeps one snapshot per publication and day (PK `publication_id, captured_on`); a null metric is one the network does not give. `social_accounts` has one row per network connected with OAuth (Threads and TikTok), CHECKs on `network` and `status` (CONNECTED, REFRESH_FAILED); tokens are stored encrypted with AES-256-GCM, `connected_by` is the administrator's id without a foreign key and `refresh_claimed_until` is the refresh lease. V82 adds `content_pillars.auto_approve` (`false`) and `social_posts.publishing` (JSONB `{startedAt, finishedAt, error}`, null until it starts); V83 adds `content_pillars.active` (`true`); V84 inserts the `TERROIR`, `WINEMAKING`, `HISTORY`, `REGION`, `TASTING` and `SERVICE` pillars, rewrites the `QUIZ` and `CURIOUS_FACT` briefs and switches `HUMOR` off. All three migrations are additive.

## Social and taste profile (V87–V89)

```mermaid
erDiagram
 USERS {
  uuid id PK
  varchar bio "NULL"
  varchar cellar_visibility
 }
 USER_FOLLOWS {
  uuid follower_id PK,FK
  uuid followee_id PK,FK
  timestamptz created_at
 }
 USER_TASTE_QUIZ {
  uuid user_id PK,FK
  varchar status
  jsonb answers "NULL"
  timestamptz updated_at
 }
 USER_TASTE_ADJUSTMENTS {
  uuid user_id PK,FK
  varchar trait PK
  smallint score
  timestamptz updated_at
 }
 USERS ||--o{ USER_FOLLOWS : follower_id
 USERS ||--o{ USER_FOLLOWS : followee_id
 USERS ||--o| USER_TASTE_QUIZ : user_id
 USERS ||--o{ USER_TASTE_ADJUSTMENTS : user_id
```

[View the full “Social and taste profile (V87–V89)” diagram](https://images.vinnot.com/docs/diagrams/v1/en/backend-diagrams-relational-model-70494a1e7e66.svg)

The three tables belong to the community module and reference `users` with `ON DELETE CASCADE`. `user_follows` (V87) stores an asymmetric follow that needs no approval: the PK `(follower_id, followee_id)` prevents duplicates, a CHECK prevents following oneself, the PK serves "who I follow" and `idx_user_follows_followee (followee_id, created_at DESC)` serves "who follows me", newest first. A block in `user_blocks` ([Community and private evidence](#community-and-private-evidence-v24)) deletes the pair's follows in both directions in the same transaction; that is a use-case rule, not an FK. `user_taste_quiz` (V88) has one row per member: `status` COMPLETED or SKIPPED, and `answers` (an object of question key to option key) present if and only if the status is COMPLETED, both enforced by CHECKs; no row means the quiz is still pending. `user_taste_adjustments` (V89) stores the member's manual palate score, one per member and trait: PK `(user_id, trait)`, CHECKs on `trait` (ACIDITY, BODY, TANNIN or SWEETNESS) and `score` (0 to 100); no row means the trait shows its computed value. The profile combines these tables with `user_taste_affinities` ([Engagement and activity](#engagement-and-activity-v52-v66v67)) and the wines' AI profiles; that computation is not persisted. The quiz seed only reaches its owner's profile: other members see the traits of the rated wines and the manual adjustments, never the quiz answers or their seed (#556). Before a profile, the suggestions or the quiz status are read, each member involved gets their `user_taste_affinities` rows recomputed only when one of their reviews or cellar entries changed after `computed_at` (the V97 indexes serve that check); the affinity percent between the viewer and another member is computed on each read and never stored. All three migrations are additive.
