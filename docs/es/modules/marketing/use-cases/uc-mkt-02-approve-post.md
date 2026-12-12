# UC-MKT-02 · Aprobar una publicación

| Campo | Valor |
|---|---|
| ID | `UC-MKT-02` |
| Módulo | [Marketing en redes](../README.md) |
| Plataformas | Web, App |
| Actores | Administrador, Proveedor de IA |
| IDs en Lucidchart | Ninguno |
| Requisitos | [`RF-WEB-MKT-05`](../requirements.md), [`RF-WEB-MKT-06`](../requirements.md), [`RF-WEB-MKT-07`](../requirements.md), [`RF-WEB-MKT-16`](../requirements.md), [`RF-WEB-MKT-36`](../requirements.md), [`RF-APK-MKT-05`](../requirements.md) |
| Casos de prueba | [`CP-MKT-08`](../testing.md), [`CP-MKT-09`](../testing.md), [`CP-MKT-10`](../testing.md), [`CP-MKT-11`](../testing.md), [`CP-MKT-12`](../testing.md), [`CP-MKT-13`](../testing.md), [`CP-MKT-34`](../testing.md), [`CP-MKT-35`](../testing.md), [`CP-MKT-36`](../testing.md), [`CP-MKT-83`](../testing.md), [`CP-MKT-84`](../testing.md), [`CP-MKT-86`](../testing.md) |

## Precondiciones

- La persona es administradora y hay publicaciones en la cola.

## Postcondiciones

- La publicación quedó aprobada, rechazada, editada o con texto nuevo, con quién lo hizo y cuándo.

## Flujo principal

1. La persona abre `/admin/social-posts`; la cola muestra las pendientes ordenadas por fecha.
2. Elige una publicación, elige el idioma (ES o EN) y revisa las placas de ese idioma (dibujadas en [`UC-MKT-04`](uc-mkt-04-render-post-media.md), o como texto si todavía no tienen imágenes), caption con la leyenda legal del idioma, hashtags, alt, CTA y la información de generación (modelo, simulada, verificación con sus problemas). Un idioma que la publicación todavía no tiene (una guardada antes de #497) aparece como pendiente con la acción Regenerar.
3. Toca «Aprobar».
4. El cliente envía `POST /admin/social-posts/{id}/approve` y la API registra quién y cuándo.

## Flujos alternativos

- 1a. La persona no es administradora: la API responde 403 y la web no muestra la entrada de menú.
- 3a. La persona toca «Rechazar» y elige un motivo predefinido opcional (y, para «Otro», un detalle opcional de hasta 500 caracteres): `POST /{id}/reject` con `{reason, detail}` deja la publicación `REJECTED`; un detalle solo de espacios, de más de 500 caracteres o junto a otro motivo responde 400 `INVALID_REJECT_REASON` y nada cambia.
- 3b. La persona edita el texto de un idioma y guarda: `PUT /{id}` con `language` (`es` o `en`) valida los límites, vuelve a agregar la leyenda legal de ese idioma si falta, deja el otro idioma como está, guarda quién editó y deja la publicación `PENDING_APPROVAL`, también si estaba aprobada; si cambió lo que se dibuja, solo se vuelven a generar las placas de ese idioma. Cada placa puede llevar su diseño (`layout`, `spot`, `versusSpot`, `chart`); un layout, spot o tipo de gráfico desconocido, o una fila de gráfico ausente (`null`), responde 400 `INVALID_POST_COPY`. Una placa `VERSUS` tiene que nombrar `spot` y `versusSpot`; si no, el 400 `INVALID_POST_COPY` trae `details[0]` con `field` `slides[i]` y `reason` `SLIDE_VERSUS_SPOTS`. Solo la edición lo controla: las publicaciones guardadas o generadas sin los dos spots se siguen cargando.
- 3c. La persona toca «Regenerar» en una pendiente, rechazada o aprobada: `POST /{id}/regenerate` pide los dos idiomas de nuevo y vuelve a `PENDING_APPROVAL`; una aprobada pierde la aprobación (quién y cuándo). Si el proveedor falla, la publicación conserva su estado y su texto y muestra el error.
- 4a. La acción no corresponde al estado, el texto editado supera un límite, o la edición no indica idioma o indica otro: 409 `INVALID_POST_TRANSITION`, 400 `INVALID_POST_COPY` o 400 `INVALID_POST_LANGUAGE`; nada cambia.

## Reglas de negocio

- Aprobar solo desde `PENDING_APPROVAL`; rechazar desde `PENDING_APPROVAL` o `APPROVED`; editar desde esas dos; regenerar desde `PENDING_APPROVAL`, `REJECTED` o `APPROVED`.
- Una generación deja la publicación pendiente de aprobación solo con texto válido en los dos idiomas; cada idioma tiene su leyenda legal y sus hashtags (siempre con `#vinnot`).
- Editar usa los mismos límites que la generación: hook ≤ 60, 3 a 7 slides, caption ≤ 600, 5 a 10 hashtags con `#vinnot`, alt ≤ 200; el diseño de una placa sigue las reglas de su layout (una placa `CHART` necesita gráfico, solo una `VERSUS` tiene segundo spot) y los spots salen del catálogo cerrado.
- `SCHEDULED`, `PUBLISHED` y `FAILED` están reservados para la fase de publicación.

## Diagrama

```mermaid
sequenceDiagram
    actor U as Administrador
    participant C as Web
    participant API as API Vinnot
    participant DB as PostgreSQL
    U->>C: Aprobar
    C->>API: POST /admin/social-posts/{id}/approve
    API->>DB: APPROVED, reviewedBy, reviewedAt
    API-->>C: SocialPostAdminResponse
```

[Ver diagrama de «UC-MKT-02 · Aprobar una publicación» completo](https://images.vinnot.com/docs/diagrams/v1/es/modules-marketing-use-cases-uc-mkt-02-approve-post-c4d129caf41f.svg)

## Código

| Capa | Ubicación |
|---|---|
| Backend | [`SocialPost.java`](../../../../../backend/src/main/java/com/vinnot/marketing/domain/model/SocialPost.java), [`SocialPostReviewService.java`](../../../../../backend/src/main/java/com/vinnot/marketing/application/service/SocialPostReviewService.java), [`SocialPostAdminController.java`](../../../../../backend/src/main/java/com/vinnot/marketing/infrastructure/web/controller/SocialPostAdminController.java) |
| Web | `AdminSocialPostsPage`, `useAdminSocialPostsViewModel`, `adminSocialPosts.service` |
| App | [`AdminSocialPostsScreen.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/AdminSocialPostsScreen.tsx), [`SocialPostEditSheet.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/SocialPostEditSheet.tsx), [`SlideDesignEditor.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/SlideDesignEditor.tsx), [`adminSocialPosts.service.ts`](../../../../../frontend-mobile/src/application/services/adminSocialPosts.service.ts) |

## Tests automáticos

- Backend: [`SocialPostTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/SocialPostTest.java), [`PostCopyTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/PostCopyTest.java), [`SocialPostReviewServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialPostReviewServiceTest.java), [`SocialPostQueryServiceTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialPostQueryServiceTest.java), [`SocialPostPresenterTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/application/service/SocialPostPresenterTest.java), [`SocialPostAdminControllerTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/web/controller/SocialPostAdminControllerTest.java), [`JdbcSocialPostRepositoryPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/JdbcSocialPostRepositoryPostgresIntegrationTest.java), [`PostCopiesTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/PostCopiesTest.java), [`PostLanguageTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/PostLanguageTest.java), [`RejectReasonTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/RejectReasonTest.java), [`SocialRejectReasonPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialRejectReasonPostgresIntegrationTest.java), [`SpotKeyTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/SpotKeyTest.java), [`MiniChartTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/domain/model/MiniChartTest.java), [`SocialSlideDesignPostgresIntegrationTest.java`](../../../../../backend/src/test/java/com/vinnot/marketing/infrastructure/persistence/SocialSlideDesignPostgresIntegrationTest.java)
- Web: [`AdminSocialPostsPage.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/AdminSocialPostsPage.test.tsx), [`useAdminSocialPostsViewModel.test.tsx`](../../../../../frontend-react/src/presentation/pages/admin/useAdminSocialPostsViewModel.test.tsx), [`useAdminSocialPosts.test.tsx`](../../../../../frontend-react/src/presentation/hooks/queries/admin/useAdminSocialPosts.test.tsx), [`adminSocialPosts.service.test.ts`](../../../../../frontend-react/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPosts.client.test.ts`](../../../../../frontend-react/src/infrastructure/api/clients/adminSocialPosts.client.test.ts), [`socialPost.test.ts`](../../../../../frontend-react/src/domain/admin/socialPost.test.ts), [`socialPostRejection.test.ts`](../../../../../frontend-react/src/domain/admin/socialPostRejection.test.ts), [`socialSlide.test.ts`](../../../../../frontend-react/src/domain/admin/socialSlide.test.ts), [`SocialPostDetail.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SocialPostDetail.test.tsx), [`SocialPostEditForm.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SocialPostEditForm.test.tsx), [`SlideDesignFields.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SlideDesignFields.test.tsx), [`SlidePreview.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SlidePreview.test.tsx), [`SlideSpot.test.tsx`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/SlideSpot.test.tsx), [`spotArt.test.ts`](../../../../../frontend-react/src/presentation/components/features/admin/social-posts/spotArt.test.ts)
- App: [`AdminSocialPostsScreen.test.tsx`](../../../../../frontend-mobile/src/presentation/features/admin/AdminSocialPostsScreen.test.tsx), [`socialSlideDesign.test.ts`](../../../../../frontend-mobile/src/domain/admin/socialSlideDesign.test.ts), [`socialPost.test.ts`](../../../../../frontend-mobile/src/domain/admin/socialPost.test.ts), [`adminSocialPosts.service.test.ts`](../../../../../frontend-mobile/src/application/services/adminSocialPosts.service.test.ts), [`adminSocialPostOperations.test.ts`](../../../../../frontend-mobile/src/application/operations/adminSocialPostOperations.test.ts), [`useAdminSocialPostsViewModel.test.ts`](../../../../../frontend-mobile/src/presentation/features/admin/social-posts/useAdminSocialPostsViewModel.test.ts), [`useAdminSocialPosts.test.tsx`](../../../../../frontend-mobile/src/presentation/hooks/queries/admin/useAdminSocialPosts.test.tsx), [`adminSocialPosts.client.test.ts`](../../../../../frontend-mobile/src/infrastructure/api/clients/adminSocialPosts.client.test.ts)
