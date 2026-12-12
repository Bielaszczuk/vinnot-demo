# UC-MKT-09 · Aprobar automáticamente por pilar

| Campo | Valor |
|---|---|
| ID | `UC-MKT-09` |
| Módulo | [Marketing en redes](../README.md) |
| Plataformas | Web, App, Solo backend |
| Actores | Administrador, Sistema |
| IDs en Lucidchart | Ninguno |
| Requisitos | [`RF-WEB-MKT-27`](../requirements.md), [`RF-WEB-MKT-28`](../requirements.md), [`RF-APK-MKT-02`](../requirements.md) |
| Casos de prueba | [`CP-MKT-56`](../testing.md), [`CP-MKT-57`](../testing.md), [`CP-MKT-58`](../testing.md), [`CP-MKT-59`](../testing.md), [`CP-MKT-60`](../testing.md), [`CP-MKT-87`](../testing.md) |

## Precondiciones

- La persona es administradora.
- `app.marketing.auto-approve.enabled` está en `true` para que corra la aprobación automática.

## Postcondiciones

- El pilar tiene su interruptor «Aprobación automática» (`auto_approve`) o «Activo» (`active`) en el valor elegido.
- Las publicaciones pendientes elegibles de un pilar con aprobación automática quedan `APPROVED` sin revisor, con el motivo `AUTO_APPROVED`.

## Flujo principal

1. La persona abre `/admin/social-posts` y, en el panel «Pilares de contenido», enciende «Aprobación automática» de un pilar.
2. El cliente envía `PUT /admin/social-posts/pillars/{code}/auto-approve` con `{"enabled": true}`.
3. La API guarda el interruptor y responde 200 con el pilar (`active`, `autoApprove` y `performance`).
4. Cada 15 minutos (`app.marketing.auto-approve.delay-ms`) el sistema lee todas las publicaciones con turno entre ahora y 24 h después (`app.marketing.auto-approve.lead`), la más próxima primero, sin límite de filas.
5. Una publicación es elegible si su pilar tiene la aprobación automática encendida, su turno todavía no llegó y está a 24 h o menos (`app.marketing.auto-approve.lead`), sus placas en español están listas y su verificación de datos es `PASSED`.
6. El sistema la aprueba con un compare-and-set contra la versión que leyó: `APPROVED`, `review.reviewedBy` nulo, `review.reason = AUTO_APPROVED` y `review.automatic = true`.
7. La página muestra «Aprobado automáticamente el <fecha>» en la revisión; la publicación sigue a [`UC-MKT-06`](uc-mkt-06-publish-post.md).

## Flujos alternativos

- 1a. La persona apaga «Activo» de un pilar: `PUT /admin/social-posts/pillars/{code}/active` con `{"enabled": false}`; el planificador deja de planificarlo. Si es el pilar `WINE_DAY`, no se planifican días del vino.
- 1b. Es el último pilar activo que rota (sin contar `APP_FEATURE`): 409 `LAST_ROTATING_PILLAR`; la página muestra «No se puede desactivar: es el último pilar activo que rota en el planificador.».
- 2a. El código del pilar no existe: 404. El cuerpo no trae `enabled`: 400.
- 1c. La aprobación automática está apagada para toda la app (`autoApproveGloballyEnabled` es `false`): el pilar conserva su interruptor, no se aprueba nada y el panel puede mostrar que el interruptor espera a `MARKETING_AUTO_APPROVE_ENABLED`.
- 5a. La verificación quedó `FLAGGED` o `SKIPPED`, las placas no están listas, el turno está a más de 24 h o ya pasó: la publicación sigue pendiente para revisión humana.
- 6a. Un administrador editó, rechazó o aprobó la publicación entre la lectura y la aprobación: el compare-and-set no escribe y la publicación queda como la dejó la persona.

## Reglas de negocio

- La aprobación automática está apagada en todos los pilares (V82) y su job está apagado por configuración.
- Una aprobación automática se distingue por `reviewedBy` nulo y el motivo `AUTO_APPROVED`; no hay revisor ni email.
- Todos los pilares nacen activos (V83); V84 deja `HUMOR` inactivo.

## Diagrama

```mermaid
sequenceDiagram
    actor U as Administrador
    participant C as Web o app
    participant API as API Vinnot
    participant DB as PostgreSQL
    participant J as SocialAutoApproveScheduler (15 min)
    U->>C: Enciende «Aprobación automática»
    C->>API: PUT /admin/social-posts/pillars/{code}/auto-approve
    API->>DB: content_pillars.auto_approve = true
    API-->>C: 200 ContentPillarResponse
    J->>DB: publicaciones con turno en las próximas 24 h
    J->>J: pilar con aprobación automática, turno futuro a 24 h o menos, placas listas, PASSED
    J->>DB: APPROVED si no cambió (compare-and-set)
```

[Ver diagrama de «UC-MKT-09 · Aprobar automáticamente por pilar» completo](https://images.vinnot.com/docs/diagrams/v1/es/modules-marketing-use-cases-uc-mkt-09-auto-approve-by-pillar-7a3ad1bcb6b2.svg)

## Código

| Capa | Ubicación |
|---|---|
| Backend | [`AutoApproveSocialPostsService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/AutoApproveSocialPostsService.java), [`ContentPillarAdminService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/ContentPillarAdminService.java), [`PostReview.java`](../../../../../backend/src/main/java/com/vinnot/marketing/domain/model/PostReview.java), [`ContentPillar.java`](../../../../../backend/src/main/java/com/vinnot/marketing/domain/model/ContentPillar.java), [`SocialPillarAdminController.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/web/controller/SocialPillarAdminController.java), [`JdbcContentPillarCatalog.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/persistence/JdbcContentPillarCatalog.java), [`SocialAutoApproveScheduler.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/scheduling/SocialAutoApproveScheduler.java) |
| Web | `ContentPillarsPanel`, `useContentPillarsPanel`, etiqueta de revisión en `SocialPostDetail` |
| App | Interruptores de pilares en `AdminSocialPostsScreen` |

## Tests automáticos

- Backend: [`AutoApproveSocialPostsServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/AutoApproveSocialPostsServiceTest.java), [`ContentPillarAdminServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/ContentPillarAdminServiceTest.java), [`ContentPillarTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/ContentPillarTest.java), [`SocialPostPublishingTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/SocialPostPublishingTest.java), [`WeeklyPlannerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/service/WeeklyPlannerTest.java), [`SocialPillarAdminControllerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/web/controller/SocialPillarAdminControllerTest.java), [`SocialPillarSwitchesPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialPillarSwitchesPostgresIntegrationTest.java), [`SocialContentRefinementMigrationPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialContentRefinementMigrationPostgresIntegrationTest.java), [`SocialPostPresenterTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialPostPresenterTest.java), [`SocialPublishingSchedulersTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/scheduling/SocialPublishingSchedulersTest.java)
- Web: [`ContentPillarsPanel.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/ContentPillarsPanel.test.tsx), [`useContentPillarsPanel.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/useContentPillarsPanel.test.tsx), [`SocialPostDetail.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SocialPostDetail.test.tsx), [`adminSocialPosts.service.test.ts`](../../../../../frontend-react/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-react/src/infrastructure/api/clients/adminSocialPosts.client.test.ts)
- App: [`AdminSocialPostsScreen.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/AdminSocialPostsScreen.test.tsx), [`SocialPillarList.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/SocialPillarList.test.tsx), [`useSocialPostSettingsViewModel.test.ts`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/useSocialPostSettingsViewModel.test.ts), [`adminSocialPosts.service.test.ts`](../../../../../frontend-mobile/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/adminSocialPosts.client.test.ts), [`socialPost.test.ts`](../../../../../frontend-mobile/src/domain/admin/socialPost.test.ts)
