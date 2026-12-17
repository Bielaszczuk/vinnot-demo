# UC-ADM-16 · Revisar sugerencias de catálogo

| Campo | Valor |
|---|---|
| ID | `UC-ADM-16` |
| Módulo | [Administración y moderación](../README.md) |
| Plataformas | Web, APK |
| Actores | Equipo de moderación (administrador o moderador) |
| IDs en Lucidchart | Ninguno |
| Requisitos | [`RF-WEB-ADM-35`](../requirements.md), [`RF-APK-ADM-34`](../requirements.md) |
| Casos de prueba | [`CP-ADM-65`](../testing.md), [`CP-ADM-66`](../testing.md), [`CP-ADM-67`](../testing.md), [`CP-ADM-68`](../testing.md), [`CP-ADM-69`](../testing.md), [`CP-ADM-70`](../testing.md), [`CP-ADM-71`](../testing.md) |

## Precondiciones

- La persona es administradora o moderadora.
- La investigación con IA guardó sugerencias pendientes para vinos a los que les faltan las uvas, la región, el país o la altitud de sus viñedos, cada una con al menos una fuente verificada ([cómo se generan](../../ai/architecture.md#sugerencias-de-catálogo-para-datos-faltantes)).

## Postcondiciones

- La sugerencia quedó aprobada, y su valor aplicado al vino, o rechazada sin cambiar el vino. Sale de la lista de pendientes.

## Flujo principal

1. La persona abre Administración › «Sugerencias de catálogo» en la web o en la app.
2. El cliente pide `GET /admin/wine-catalog-suggestions` (20 por página) y muestra las pendientes, de la más antigua a la más nueva: el vino y su bodega, el dato propuesto (uvas con su porcentaje cuando se conoce, región, país o altitud del viñedo), la entrada del catálogo que coincide con una región o un país, las fuentes verificadas, la confianza y la fecha.
3. La persona revisa las fuentes y elige «Aprobar».
4. El cliente envía `POST /admin/wine-catalog-suggestions/{id}/approve`.
5. La API aplica el valor al vino y marca la sugerencia como aprobada; la fila sale de la lista.

## Flujos alternativos

- 2a. No hay sugerencias pendientes: se muestra el estado vacío.
- 3a. La persona elige «Rechazar»: el cliente envía `POST /admin/wine-catalog-suggestions/{id}/reject`, la sugerencia queda rechazada y el vino no cambia.
- 3b. La sugerencia es de una región o un país que no coincide con una sola entrada del catálogo: el cliente abre «Elegí la entrada del catálogo» y la persona elige una (la región se puede filtrar por país); el cliente la envía como `catalogId`. Sin elegir una entrada no se envía nada. La API responde 422 `CATALOG_SUGGESTION_UNRESOLVED` a una aprobación así sin `catalogId`, y el cliente abre el selector.
- 5a. El vino ya tiene ese dato: la API responde 422 `CATALOG_SUGGESTION_OUTDATED`; el cliente quita «Aprobar» de esa fila y avisa que solo se puede rechazar.
- 5b. Otra persona ya revisó la sugerencia: la API responde 422 `CATALOG_SUGGESTION_ALREADY_REVIEWED` y la fila sale de la lista.
- 5c. La entrada elegida no existe, pertenece a otro país que el del vino, o se envió `catalogId` para unas uvas o una altitud: la API responde 400 `INVALID_CATALOG_SUGGESTION_CHOICE` y el selector muestra el error.

## Reglas de negocio

- Una sugerencia nunca cambia el catálogo por sí misma: solo la aprobación de un administrador o moderador aplica un valor al vino ([regla de IA](../../ai/README.md)).
- Aprobar aplica el valor solo si el campo del vino sigue vacío. Las uvas toman su grafía del catálogo y escriben la composición y la lista de uvas, y reemplazan un marcador como «Blend» o «Corte»; una altitud escribe el rango de los viñedos del vino; una región o un país se resuelve a una entrada existente, la coincidente o la elegida. Aprobar una región también asigna su país cuando el vino no tenía. Nada se crea en el catálogo.
- La aprobación bloquea primero la sugerencia y luego el vino, así que dos personas nunca aplican la misma sugerencia dos veces.
- Aprobar cambia los datos del vino, así que su perfil de IA queda desactualizado y la renovación en segundo plano lo regenera.
- Hay como máximo una sugerencia pendiente por vino y dato; las revisadas se conservan como registro de la revisión.

## Diagrama

```mermaid
sequenceDiagram
    actor U as Persona del equipo
    participant C as Web o app
    participant API as API Vinnot
    participant DB as PostgreSQL
    C->>API: GET /admin/wine-catalog-suggestions
    U->>C: Revisa las fuentes y aprueba
    C->>API: POST /admin/wine-catalog-suggestions/{id}/approve
    API->>DB: Bloquea la sugerencia y el vino
    API->>DB: Aplica el valor y marca la sugerencia
    C->>C: Quita la fila de la lista
```

[Ver diagrama de «UC-ADM-16 · Revisar sugerencias de catálogo» completo](https://images.vinnot.com/docs/diagrams/v1/es/modules-admin-use-cases-uc-adm-16-review-catalog-suggestions-026fdc54d406.svg)

## Código

| Capa | Ubicación |
|---|---|
| Endpoints | `GET /admin/wine-catalog-suggestions`, `POST /admin/wine-catalog-suggestions/{id}/approve`, `POST /admin/wine-catalog-suggestions/{id}/reject` |
| Backend | [`WineCatalogSuggestionAdminController.java`](../../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineCatalogSuggestionAdminController.java), [`ListPendingWineCatalogSuggestionsQueryHandler.java`](../../../../../backend/src/main/java/com/vinnot/wine/application/query/handler/ListPendingWineCatalogSuggestionsQueryHandler.java), [`ReviewWineCatalogSuggestionCommandHandler.java`](../../../../../backend/src/main/java/com/vinnot/wine/application/command/handler/ReviewWineCatalogSuggestionCommandHandler.java), [`WineCatalogSuggestion.java`](../../../../../backend/src/main/java/com/vinnot/wine/domain/model/WineCatalogSuggestion.java), [`WineCatalogSuggestionPersistenceAdapter.java`](../../../../../backend/src/main/java/com/vinnot/wine/infrastructure/persistence/adapter/WineCatalogSuggestionPersistenceAdapter.java), [`V107__wine_catalog_suggestions.sql`](../../../../../backend/src/main/resources/db/migration/V107__wine_catalog_suggestions.sql), [`V109__verified_wine_catalog_suggestions.sql`](../../../../../backend/src/main/resources/db/migration/V109__verified_wine_catalog_suggestions.sql) |
| Web | [`AdminCatalogSuggestionsPage.tsx`](../../../../../frontend-react/src/presentation/pages/admin/AdminCatalogSuggestionsPage.tsx), [`useAdminCatalogSuggestionsViewModel.ts`](../../../../../frontend-react/src/presentation/pages/admin/useAdminCatalogSuggestionsViewModel.ts), [`CatalogChoiceDialog.tsx`](../../../../../frontend-react/src/presentation/pages/admin/catalog-suggestions/CatalogChoiceDialog.tsx), [`adminCatalogSuggestions.service.ts`](../../../../../frontend-react/src/application/services/adminCatalogSuggestions.service.ts), [`catalogSuggestion.ts`](../../../../../frontend-react/src/domain/admin/catalogSuggestion.ts) |
| App | [`AdminCatalogSuggestionsScreen.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/AdminCatalogSuggestionsScreen.tsx), [`useAdminCatalogSuggestionsViewModel.ts`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/useAdminCatalogSuggestionsViewModel.ts), [`CatalogSuggestionChoice.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/CatalogSuggestionChoice.tsx), [`adminCatalogSuggestions.service.ts`](../../../../../frontend-mobile/src/application/services/adminCatalogSuggestions.service.ts), [`catalogSuggestion.ts`](../../../../../frontend-mobile/src/domain/admin/catalogSuggestion.ts) |

## Tests automáticos

- Backend: [`WineCatalogSuggestionTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/domain/model/WineCatalogSuggestionTest.java), [`ReviewWineCatalogSuggestionCommandHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/application/command/handler/ReviewWineCatalogSuggestionCommandHandlerTest.java), [`ListPendingWineCatalogSuggestionsQueryHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/application/query/handler/ListPendingWineCatalogSuggestionsQueryHandlerTest.java), [`WineCatalogSuggestionAdminControllerTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/infrastructure/web/controller/WineCatalogSuggestionAdminControllerTest.java), [`WineCatalogSuggestionPersistencePostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/infrastructure/persistence/WineCatalogSuggestionPersistencePostgresIntegrationTest.java)
- Web: [`AdminCatalogSuggestionsPage.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/AdminCatalogSuggestionsPage.test.tsx), [`useAdminCatalogSuggestionsViewModel.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/useAdminCatalogSuggestionsViewModel.test.tsx), [`useAdminCatalogSuggestions.test.tsx`](../../../../../frontend-react/src/presentation/hooks/queries/admin/useAdminCatalogSuggestions.test.tsx), [`adminCatalogSuggestions.service.test.ts`](../../../../../frontend-react/src/application/services/adminCatalogSuggestions.service.test.ts), [`adminCatalogSuggestions.client.test.ts`](../../../../../frontend-react/src/infrastructure/api/clients/adminCatalogSuggestions.client.test.ts), [`catalogSuggestion.test.ts`](../../../../../frontend-react/src/domain/admin/catalogSuggestion.test.ts)
- App: [`AdminCatalogSuggestionsScreen.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/AdminCatalogSuggestionsScreen.test.tsx), [`CatalogSuggestionChoice.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/CatalogSuggestionChoice.test.tsx), [`useAdminCatalogSuggestionsViewModel.test.ts`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/useAdminCatalogSuggestionsViewModel.test.ts), [`adminCatalogSuggestionOperations.test.ts`](../../../../../frontend-mobile/src/application/operations/adminCatalogSuggestionOperations.test.ts), [`adminCatalogSuggestions.service.test.ts`](../../../../../frontend-mobile/src/application/services/adminCatalogSuggestions.service.test.ts), [`adminCatalogSuggestions.client.test.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/adminCatalogSuggestions.client.test.ts), [`catalogSuggestion.test.ts`](../../../../../frontend-mobile/src/domain/admin/catalogSuggestion.test.ts)
