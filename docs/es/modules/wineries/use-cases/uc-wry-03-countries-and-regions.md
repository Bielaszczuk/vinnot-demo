# UC-WRY-03 · Consultar países y regiones

| Campo | Valor |
|---|---|
| ID | `UC-WRY-03` |
| Módulo | [Bodegas y regiones](../README.md) |
| Plataformas | Web, APK |
| Actores | Usuario autenticado |
| IDs en Lucidchart | Ninguno |
| Requisitos | Ninguno |
| Casos de prueba | [`CP-WRY-10`](../testing.md), [`CP-WRY-11`](../testing.md), [`CP-WRY-12`](../testing.md) |

## Precondiciones

- La persona tiene sesión iniciada y abre una pantalla con filtro o selector de país y región.

## Postcondiciones

- El selector ofrece los países y las regiones del país elegido.

## Flujo principal

1. El cliente pide la lista de países.
2. La persona elige un país.
3. El cliente pide las regiones de ese país.
4. La persona elige una región.

## Flujos alternativos

- 2a. La persona cambia el país: se borra la región elegida y se cargan las del país nuevo.
- 3a. El país no tiene regiones o no existe: la API devuelve una lista vacía.

## Reglas de negocio

- Las listas no se paginan y vienen ordenadas por nombre sin distinguir mayúsculas.
- Países y regiones se cargan con las migraciones de referencia y no se editan desde la aplicación.
- Cada región trae `averageAltitudeMeters` nullable, la altitud promedio de los viñedos que V106 carga para las regiones vitícolas con un dato confiable (#563); los perfiles de IA la usan como referencia regional.
- Cada región trae además `altitudeMinMeters`, `altitudeMaxMeters` y `altitudeTypicalMeters` nullable (V110, #567): el rango de altitud de los viñedos con fuentes, cargado solo desde investigación revisada; `V111` carga los rangos revisados de 425 regiones, identificadas por su ID de producción, así que en una base con otros IDs no cambia ninguna fila. Los perfiles de IA prefieren la altitud del viñedo del propio vino, después este rango y por último el promedio.
- La web guarda estas listas en caché 30 minutos.
- Las usan los filtros de [vinos](../../wines/README.md), [eventos](../../events/README.md) y [rutas del vino](../../wine-routes/README.md).

## Diagrama

```mermaid
sequenceDiagram
    participant C as Web o app
    participant API as API Vinnot
    actor U as Persona
    participant DB as PostgreSQL
    C->>API: GET /regions/countries
    U->>C: Elige un país
    C->>API: GET /regions/country/{countryId}
    API->>DB: Regiones del país
    API->>C: Lista de regiones
```

[Ver diagrama de «UC-WRY-03 · Consultar países y regiones» completo](https://images.vinnot.com/docs/diagrams/v1/es/modules-wineries-use-cases-uc-wry-03-countries-and-regions-0bf2f8370132.svg)

## Código

| Capa | Ubicación |
|---|---|
| Endpoints | `GET /regions/countries`, `GET /regions`, `GET /regions/country/{countryId}` |
| Backend | [`RegionController.java`](../../../../../backend/src/main/java/com/vinnot/region/infrastructure/web/controller/RegionController.java), [`GetAllCountriesQueryHandler.java`](../../../../../backend/src/main/java/com/vinnot/region/application/query/GetAllCountriesQueryHandler.java), [`GetAllRegionsQueryHandler.java`](../../../../../backend/src/main/java/com/vinnot/region/application/query/GetAllRegionsQueryHandler.java), [`GetRegionsByCountryQueryHandler.java`](../../../../../backend/src/main/java/com/vinnot/region/application/query/GetRegionsByCountryQueryHandler.java) |
| Web | [`useCountries.ts`](../../../../../frontend-react/src/presentation/hooks/queries/wine/useCountries.ts), [`useRegions.ts`](../../../../../frontend-react/src/presentation/hooks/queries/wine/useRegions.ts), [`regions.service.ts`](../../../../../frontend-react/src/application/services/regions.service.ts), [`regions.client.ts`](../../../../../frontend-react/src/infrastructure/api/clients/regions.client.ts) |
| App | [`regions.client.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/regions.client.ts) |

## Tests automáticos

- Backend: [`GetAllCountriesQueryHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/region/application/query/GetAllCountriesQueryHandlerTest.java), [`GetAllRegionsQueryHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/region/application/query/GetAllRegionsQueryHandlerTest.java), [`GetRegionsByCountryQueryHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/region/application/query/GetRegionsByCountryQueryHandlerTest.java)
- Web: [`regions.service.test.ts`](../../../../../frontend-react/src/application/services/regions.service.test.ts)
- App: [`regions.service.test.ts`](../../../../../frontend-mobile/src/application/services/regions.service.test.ts)
