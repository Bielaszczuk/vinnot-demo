# UC-ADM-16 · Review catalog suggestions

| Field | Value |
|---|---|
| ID | `UC-ADM-16` |
| Module | [Administration and moderation](../README.md) |
| Platforms | Web, APK |
| Actors | Moderation team (administrator or moderator) |
| Lucidchart IDs | None |
| Requirements | [`RF-WEB-ADM-35`](../requirements.md), [`RF-APK-ADM-34`](../requirements.md) |
| Test cases | [`CP-ADM-65`](../testing.md), [`CP-ADM-66`](../testing.md), [`CP-ADM-67`](../testing.md), [`CP-ADM-68`](../testing.md), [`CP-ADM-69`](../testing.md), [`CP-ADM-70`](../testing.md), [`CP-ADM-71`](../testing.md) |

## Preconditions

- The person is an administrator or a moderator.
- AI research stored pending suggestions for wines that lack their grapes, region, country or vineyard altitude, each with at least one verified source ([how they are produced](../../ai/architecture.md#catalog-suggestions-for-missing-data)).

## Postconditions

- The suggestion was approved, and its value applied to the wine, or rejected without changing the wine. It leaves the pending list.

## Main flow

1. The person opens Administration › “Catalog suggestions” on the web or in the app.
2. The client calls `GET /admin/wine-catalog-suggestions` (20 per page) and shows the pending ones, oldest first: the wine and its winery, the proposed data (grapes with their share when known, region, country or vineyard altitude), the catalog entry that matches a region or a country, the verified sources, the confidence and the date.
3. The person checks the sources and chooses “Approve”.
4. The client sends `POST /admin/wine-catalog-suggestions/{id}/approve`.
5. The API applies the value to the wine and marks the suggestion as approved; the row leaves the list.

## Alternative flows

- 2a. There are no pending suggestions: the empty state is shown.
- 3a. The person chooses “Reject”: the client sends `POST /admin/wine-catalog-suggestions/{id}/reject`, the suggestion is rejected and the wine does not change.
- 3b. The suggestion is a region or a country that matches no single catalog entry: the client opens “Choose the catalog entry” and the person picks one (regions can be narrowed by country); the client sends it as `catalogId`. Without a chosen entry nothing is sent. The API answers 422 `CATALOG_SUGGESTION_UNRESOLVED` to such an approval without `catalogId`, and the client opens the picker.
- 5a. The wine already has that data: the API answers 422 `CATALOG_SUGGESTION_OUTDATED`; the client removes “Approve” from that row and explains that it can only be rejected.
- 5b. Someone else already reviewed the suggestion: the API answers 422 `CATALOG_SUGGESTION_ALREADY_REVIEWED` and the row leaves the list.
- 5c. The chosen entry does not exist, belongs to a country other than the wine's, or a `catalogId` was sent for grapes or an altitude: the API answers 400 `INVALID_CATALOG_SUGGESTION_CHOICE` and the picker shows the error.

## Business rules

- A suggestion never changes the catalog by itself: only an administrator's or moderator's approval applies a value to the wine ([AI rule](../../ai/README.md)).
- Approval applies the value only while the wine's field is still empty. Grapes take their catalog spelling, write both the composition and the grape list, and replace a placeholder such as “Blend” or “Corte”; an altitude writes the range of the wine's vineyards; a region or a country resolves to an existing entry, the matching one or the chosen one. Approving a region also sets its country when the wine had none. Nothing is created in the catalog.
- Approval locks the suggestion first and then the wine, so two people never apply the same suggestion twice.
- Approval changes the wine's data, so its AI profile becomes outdated and the background refresh regenerates it.
- There is at most one pending suggestion per wine and field; reviewed ones are kept as the review trail.

## Diagram

```mermaid
sequenceDiagram
    actor U as Team member
    participant C as Web or app
    participant API as Vinnot API
    participant DB as PostgreSQL
    C->>API: GET /admin/wine-catalog-suggestions
    U->>C: Checks the sources and approves
    C->>API: POST /admin/wine-catalog-suggestions/{id}/approve
    API->>DB: Locks the suggestion and the wine
    API->>DB: Applies the value and marks the suggestion
    C->>C: Removes the row from the list
```

[View the full “UC-ADM-16 · Review catalog suggestions” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-admin-use-cases-uc-adm-16-review-catalog-suggestions-9e60b23a3935.svg)

## Code

| Layer | Location |
|---|---|
| Endpoints | `GET /admin/wine-catalog-suggestions`, `POST /admin/wine-catalog-suggestions/{id}/approve`, `POST /admin/wine-catalog-suggestions/{id}/reject` |
| Backend | [`WineCatalogSuggestionAdminController.java`](../../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineCatalogSuggestionAdminController.java), [`ListPendingWineCatalogSuggestionsQueryHandler.java`](../../../../../backend/src/main/java/com/vinnot/wine/application/query/handler/ListPendingWineCatalogSuggestionsQueryHandler.java), [`ReviewWineCatalogSuggestionCommandHandler.java`](../../../../../backend/src/main/java/com/vinnot/wine/application/command/handler/ReviewWineCatalogSuggestionCommandHandler.java), [`WineCatalogSuggestion.java`](../../../../../backend/src/main/java/com/vinnot/wine/domain/model/WineCatalogSuggestion.java), [`WineCatalogSuggestionPersistenceAdapter.java`](../../../../../backend/src/main/java/com/vinnot/wine/infrastructure/persistence/adapter/WineCatalogSuggestionPersistenceAdapter.java), [`V107__wine_catalog_suggestions.sql`](../../../../../backend/src/main/resources/db/migration/V107__wine_catalog_suggestions.sql), [`V109__verified_wine_catalog_suggestions.sql`](../../../../../backend/src/main/resources/db/migration/V109__verified_wine_catalog_suggestions.sql) |
| Web | [`AdminCatalogSuggestionsPage.tsx`](../../../../../frontend-react/src/presentation/pages/admin/AdminCatalogSuggestionsPage.tsx), [`useAdminCatalogSuggestionsViewModel.ts`](../../../../../frontend-react/src/presentation/pages/admin/useAdminCatalogSuggestionsViewModel.ts), [`CatalogChoiceDialog.tsx`](../../../../../frontend-react/src/presentation/pages/admin/catalog-suggestions/CatalogChoiceDialog.tsx), [`adminCatalogSuggestions.service.ts`](../../../../../frontend-react/src/application/services/adminCatalogSuggestions.service.ts), [`catalogSuggestion.ts`](../../../../../frontend-react/src/domain/admin/catalogSuggestion.ts) |
| App | [`AdminCatalogSuggestionsScreen.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/AdminCatalogSuggestionsScreen.tsx), [`useAdminCatalogSuggestionsViewModel.ts`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/useAdminCatalogSuggestionsViewModel.ts), [`CatalogSuggestionChoice.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/CatalogSuggestionChoice.tsx), [`adminCatalogSuggestions.service.ts`](../../../../../frontend-mobile/src/application/services/adminCatalogSuggestions.service.ts), [`catalogSuggestion.ts`](../../../../../frontend-mobile/src/domain/admin/catalogSuggestion.ts) |

## Automated tests

- Backend: [`WineCatalogSuggestionTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/domain/model/WineCatalogSuggestionTest.java), [`ReviewWineCatalogSuggestionCommandHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/application/command/handler/ReviewWineCatalogSuggestionCommandHandlerTest.java), [`ListPendingWineCatalogSuggestionsQueryHandlerTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/application/query/handler/ListPendingWineCatalogSuggestionsQueryHandlerTest.java), [`WineCatalogSuggestionAdminControllerTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/infrastructure/web/controller/WineCatalogSuggestionAdminControllerTest.java), [`WineCatalogSuggestionPersistencePostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/wine/infrastructure/persistence/WineCatalogSuggestionPersistencePostgresIntegrationTest.java)
- Web: [`AdminCatalogSuggestionsPage.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/AdminCatalogSuggestionsPage.test.tsx), [`useAdminCatalogSuggestionsViewModel.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/useAdminCatalogSuggestionsViewModel.test.tsx), [`useAdminCatalogSuggestions.test.tsx`](../../../../../frontend-react/src/presentation/hooks/queries/admin/useAdminCatalogSuggestions.test.tsx), [`adminCatalogSuggestions.service.test.ts`](../../../../../frontend-react/src/application/services/adminCatalogSuggestions.service.test.ts), [`adminCatalogSuggestions.client.test.ts`](../../../../../frontend-react/src/infrastructure/api/clients/adminCatalogSuggestions.client.test.ts), [`catalogSuggestion.test.ts`](../../../../../frontend-react/src/domain/admin/catalogSuggestion.test.ts)
- App: [`AdminCatalogSuggestionsScreen.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/AdminCatalogSuggestionsScreen.test.tsx), [`CatalogSuggestionChoice.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/CatalogSuggestionChoice.test.tsx), [`useAdminCatalogSuggestionsViewModel.test.ts`](../../../../../frontend-mobile/src/presentation/features/admin/catalog-suggestions/useAdminCatalogSuggestionsViewModel.test.ts), [`adminCatalogSuggestionOperations.test.ts`](../../../../../frontend-mobile/src/application/operations/adminCatalogSuggestionOperations.test.ts), [`adminCatalogSuggestions.service.test.ts`](../../../../../frontend-mobile/src/application/services/adminCatalogSuggestions.service.test.ts), [`adminCatalogSuggestions.client.test.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/adminCatalogSuggestions.client.test.ts), [`catalogSuggestion.test.ts`](../../../../../frontend-mobile/src/domain/admin/catalogSuggestion.test.ts)
