# Wineries and regions

The wineries that make the catalog's wines, and the countries and regions that
place them. Each winery has a page with its description, map, contact details
and wines; countries and regions feed the catalog filters and link wineries,
wines, events and routes. Creating, editing and removing wineries is in
[Administration](../admin/README.md); each winery's wines are read from
[Wines](../wines/README.md).

- Module code: `WRY`.
- Backend: packages [`winery`](../../../../backend/src/main/java/com/vinnot/winery/) and [`region`](../../../../backend/src/main/java/com/vinnot/region/).
- [Use cases](use-cases/README.md) · [Requirements](requirements.md) ·
  [Architecture](architecture.md) · [Testing](testing.md)

## Actors

| Actor | What they do in this module |
|---|---|
| Signed-in user | Opens a winery page, searches wineries in the app and reads countries and regions |
| Geocoding service (Google) | Places on the map a winery that has no coordinates |

## Business rules

| Rule | Detail | Where |
|---|---|---|
| Access | Wineries, countries and regions need a session | [`SecurityConfig.java`](../../../../backend/src/main/java/com/vinnot/shared/infrastructure/config/SecurityConfig.java) |
| Search | Text within the name, legal name or SEO name, ignoring case but not accents ("bodega lopez" does not find "Bodega López"; `%`, `_` and `\` match literally), with a country filter (name or ISO code) and a region-name filter, both ignoring case; active wineries only | [`SearchWineriesQueryHandler.java`](../../../../backend/src/main/java/com/vinnot/winery/application/query/handler/SearchWineriesQueryHandler.java) |
| Paging | Pages of 20 by default and up to 100 | [`SearchWineriesQueryHandler.java`](../../../../backend/src/main/java/com/vinnot/winery/application/query/handler/SearchWineriesQueryHandler.java) |
| Coordinates | Latitude between -90 and 90 and longitude between -180 and 180; a winery can have an address without coordinates | [`winery/domain`](../../../../backend/src/main/java/com/vinnot/winery/domain/) |
| Geocoding | When coordinates are missing, the page looks them up and the API only saves them with the `WINERY_UPDATE` permission | [`WineryController.java`](../../../../backend/src/main/java/com/vinnot/winery/infrastructure/web/controller/WineryController.java) |
| Countries and regions | Full lists, not paged, ordered by name | [`RegionController.java`](../../../../backend/src/main/java/com/vinnot/region/infrastructure/web/controller/RegionController.java) |
| Usage limits | 180 winery reads per minute and 1500 per day ([daily catalog quota](../../backend/architecture/security-and-authorization.md#daily-catalog-quota): beyond it, 429 and a signed-in account is locked), and 300 per minute for the rest | [`RateLimitPolicyResolver.java`](../../../../backend/src/main/java/com/vinnot/shared/infrastructure/security/RateLimitPolicyResolver.java) |

## Where it lives

| Part | Location |
|---|---|
| API | [`WineryController`](../../../../backend/src/main/java/com/vinnot/winery/infrastructure/web/controller/WineryController.java) and [`RegionController`](../../../../backend/src/main/java/com/vinnot/region/infrastructure/web/controller/RegionController.java) |
| Web | Page in [`pages/wineries`](../../../../frontend-react/src/presentation/pages/wineries/) and components in [`features/winery`](../../../../frontend-react/src/presentation/components/features/winery/) |
| App | Screens in `frontend-mobile/app/(app)/wineries` and logic in [`features/winery`](../../../../frontend-mobile/src/presentation/features/winery/) |

## Data

Tables created in `V1__baseline_schema.sql`; `regions` gains the vineyard altitude in `V106` and `V110`.

```mermaid
erDiagram
    countries ||--o{ regions : contains
    countries ||--o{ wineries : places
    regions ||--o{ wineries : places
    wineries ||--o{ wines : makes
    wineries ||--o{ route_wineries : joins
    countries {
        uuid id PK
        varchar code
        varchar name
        timestamptz created_at
    }
    regions {
        uuid id PK
        varchar name
        uuid country_id FK
        timestamptz created_at
        int average_altitude_m
        int altitude_min_m
        int altitude_max_m
        int altitude_typical_m
        jsonb altitude_sources
    }
    wineries {
        uuid id PK
        varchar name
        varchar slug
        text description_es
        text description_en
        uuid country_id FK
        uuid region_id FK
        varchar subregion
        varchar address
        numeric latitude
        numeric longitude
        varchar phone
        varchar email
        varchar website
        varchar logo_url
        varchar image_url
        varchar background_image_url
        int established_year
        int wines_count
        numeric ratings_average
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }
    route_wineries {
        uuid route_id PK,FK
        uuid winery_id PK,FK
    }
    wines {
        uuid id PK
        uuid winery_id FK
    }
```

[View the full “Wineries and regions · Data” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-wineries-readme-d8585dd77507.svg)

`route_wineries` links wineries with [Wine routes](../wine-routes/README.md).

A region's altitude, in meters: `average_altitude_m` (`V106`) is the cited average for the wine
regions that have one, and `altitude_min_m`, `altitude_max_m` and `altitude_typical_m` (`V110`) the
range with its sources in `altitude_sources jsonb`. The `CHECK` constraints keep every value within
0–6000, require the lowest and highest together, the lowest not above the highest, and the typical
between both. `RegionResponse` exposes the average and the range, but not `altitude_sources`. `V111`
seeds the reviewed ranges for 425 regions, matched by their production ID.
