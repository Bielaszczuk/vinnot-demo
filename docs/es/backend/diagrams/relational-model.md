# DER detallado por contexto

## Notación y alcance

Este DER describe el esquema acumulado de Flyway V1–V111. Presenta columnas
relevantes para identidad, relaciones e invariantes; el diccionario completo de
atributos está en el [modelo de datos](../data/database-model.md) y en las
migraciones. No es un diagrama de clases JPA.

`PK` = clave primaria; `FK` = clave foránea; `UK` = unicidad individual.
Un comentario `NULL` indica columna opcional. Las claves únicas compuestas se
explican debajo de cada bloque, sin marcar cada columna como única por separado.
`||` indica exactamente uno; `|o`, cero o uno; `o{`, cero o muchos.
Tablas ancla repetidas en varios bloques representan la misma tabla física.

## Identidad y credenciales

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

[Ver diagrama de «Identidad y credenciales» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-eaf8c8cab1af.svg)

Todos los enlaces a usuario de este bloque usan `ON DELETE CASCADE`. Identidad social tiene unicidad compuesta `(provider, provider_subject)` y `(user_id, provider)`. El token de acción guarda `used_at`, no un enum de estado. `target_value` se agrega en V7 para el cambio de email. V57 amplía `lock_reason` a 300 caracteres. Refresh guarda hash y referencia al hash reemplazante; esa referencia es texto, no FK. V87 agrega la `bio` pública de `users` (hasta 160 caracteres, opcional) y `cellar_visibility` (`varchar(20) NOT NULL`, por defecto PUBLIC, CHECK PUBLIC, FOLLOWERS o PRIVATE); ver [Social y perfil de gustos](#social-y-perfil-de-gustos-v87v89).

## Autorización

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

[Ver diagrama de «Autorización» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-e4c9f095fc58.svg)

`role_permissions` tiene PK compuesta. `user_roles` tiene índice único `(user_id, role_id)` incorporado en V15; no se representa como PK. Todas las FKs de las asociaciones son CASCADE. Los permisos cargados para emitir authorities se describen en [seguridad](../architecture/security-and-authorization.md).

## Geografía y catálogo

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

[Ver diagrama de «Geografía y catálogo» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-8970d414f527.svg)

`regions(name, country_id)` es único. Borrar país elimina sus regiones; vínculos de vinos y bodegas con país/región, vino con bodega y vino con creador se ponen en NULL. El read model se elimina por CASCADE con el vino. La FK permite cero o una proyección por vino; backfill y triggers mantienen una fila por vino durante las escrituras ordinarias. `wine_type` y las uvas JSONB no son FKs a catálogos. `grape_composition` (V108) es un arreglo JSON de `{grape, percent}` con los mismos nombres y orden que `grapes`; la altitud del viñedo del vino exige ambos extremos o ninguno, entre 0 y 6000 m, con mínimo ≤ máximo. En `regions`, `average_altitude_m` (V106) y `altitude_min_m`, `altitude_max_m`, `altitude_typical_m` (V110) admiten 0–6000 m; el rango exige ambos extremos o ninguno y la altitud típica queda entre ellos. `altitude_sources` guarda las fuentes del rango.

## Comunidad y cava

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

[Ver diagrama de «Comunidad y cava» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-9012f62031fb.svg)

Todas estas FKs son CASCADE. Claves únicas compuestas: reseña `(wine_id, user_id)`, like `(review_id, user_id)` y cava `(user_id, wine_id)`. El rating de cava es opcional y el de reseña obligatorio; ambos van de 0.1 a 5.0 con un decimal (el de cava vive en `rating_decimal`, que agrega V71 en #455; el entero `rating` 1–5 se conserva y se escribe junto a él para la revisión anterior del backend). Ambas tablas guardan una `vintage` probada opcional (V64) con CHECK 1800–2100. Contadores y promedio son datos derivados coordinados por casos de uso, no relaciones adicionales.

## Eventos e inscripciones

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

[Ver diagrama de «Eventos e inscripciones» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-09b1a26a986f.svg)

Todas las FKs son CASCADE. V8 reemplaza la PK `(event_id, user_id)` original por `id`. El índice único parcial `uk_event_registrations_active_user` cubre REQUESTED, AWAITING_PAYMENT, AWAITING_ATTENDEE_CONFIRMATION, CONFIRMED y WAITLISTED. Permite historial terminal del mismo usuario/evento. Las columnas SQL `version` existen; el mecanismo usado por los repositorios del flujo es `PESSIMISTIC_WRITE`. Estados y pagos tienen CHECK independientes; ver [máquinas de estado](domain-state-machines.md). V40 agrega `events.timezone` y `last_actor_id`, sin FK; V44, `schedule_version`; V45 y V48, los recordatorios `reminded_at` y `reminded_soon_at`.

## Rutas y paradas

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

[Ver diagrama de «Rutas y paradas» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-a8c49df0b8a7.svg)

Todas las FKs son CASCADE. País y región de ruta son textos, no IDs geográficos. `wine_route_stops` no tiene FK a bodega: representa una parada con datos propios. `route_wineries` es una asociación separada con PK compuesta; no reemplaza el orden ni los atributos de las paradas.

## Propuestas y contenido generado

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

[Ver diagrama de «Propuestas y contenido generado» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-3168879181ad.svg)

Autor de submission: CASCADE; revisor y vinos resultantes: SET NULL. V41 agrega país, región y bodega del catálogo, también SET NULL, y `proposed_grapes`, las uvas que no están en `grape_types`. Confianza admite NULL o [0,1]. Perfil es único por `(wine_id, language)` y comparación por `(wine_a_id, wine_b_id, language)`; sus FKs son CASCADE. La aplicación canonicaliza el par antes de persistir. `owner_id` del lease es el identificador de la ejecución coordinada, no una FK a usuario. La fila de lease no contiene el resultado IA ni bytes de imagen. Las sugerencias de catálogo (V107, V109) borran en CASCADE con el vino y ponen el revisor en NULL; `field` admite `GRAPES`, `REGION`, `COUNTRY` y `ALTITUDE`, `status` admite `PENDING`, `APPROVED` y `REJECTED`, y existe a lo sumo una sugerencia pendiente por `(wine_id, field)`. Una sugerencia nunca cambia el catálogo por sí sola.

### Coordinación sin relación a usuarios

`ai_generation_leases` no tiene FKs; su independencia se representa en esta tabla:

| Columna | Tipo | Restricción |
|---|---|---|
| `lock_key` | varchar(255) | PK |
| `owner_id` | uuid | NOT NULL, identificador de ejecución |
| `expires_at` | timestamptz | NOT NULL, índice de expiración |

## Reservas monetarias IA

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

[Ver diagrama de «Reservas monetarias IA» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-38f405abb9f8.svg)

V23 impone cantidades no negativas y estados PENDING, UNKNOWN o ACCOUNTED.
Las reservas monetarias son durables; las leases de capacidad son temporales.
No existen FKs desde este registro hacia usuarios ni contenido del catálogo.

## Catálogos sin FK de negocio

`wine_types`, `event_types` y `event_statuses` tienen `id UUID` como PK, `code`
único, etiquetas `name_es`/`name_en`, `active` y `sort_order`; los estados agregan
`is_terminal`. `grape_types` tiene PK `id`, nombre único, `name_es`, `category`
y `is_active`. Se consultan como referencia; las columnas de tipo/estado de
negocio y la lista JSONB de uvas no se relacionan con ellos mediante FK.

## Trazabilidad

- V1: tablas base, PK/FK, unicidad y acciones de borrado.
- V5–V7: identidades sociales, tokens de acción, onboarding y email objetivo.
- V8–V9: inscripciones, restricciones de capacidad y ubicación del evento.
- V10–V11: submissions, revisor, cuarentena y estados.
- V12–V13: idiomas canónicos, comparación y leases.
- V14–V16: read model, índices y estadísticas de búsqueda.
- V17–V18: versiones de sesión y efectos externos durables.
- V19–V20: revisión del catálogo y recibos de soporte público.
- V21–V22: aceptación versionada de términos e historial de publicación de eventos.
- V23: reservas de gasto de IA.
- V24–V26: reportes de comunidad, bloqueos de cuentas, conservación de casos cerrados y decisiones de publicación.
- V27: inventario y presupuestos de imágenes gestionadas.
- V28: teléfono privado del usuario.
- V29–V38: pagos online, inscripciones gestionadas por el proveedor, índice de asistente, notificaciones de inscripción, canales de retorno y triggers que despiertan la conciliación.
- V39: idioma preferido y zona horaria del usuario.
- V40: zona horaria del evento y usuario que actuó en cada cambio de inscripción.
- V41: referencias de catálogo (país, región, bodega) y uvas propuestas en submissions.
- V42–V43: preferencias de notificación, historial de consentimiento de marketing y supresiones de email.
- V44: versión de horario del evento y avisos de cancelación.
- V45, V48: recordatorios de inscripción.
- V46–V47, V51: dispositivos push, envíos deduplicados, tickets de recibo e índice por categoría.
- V49: resúmenes push del organizador.
- V50: área de eventos cercanos del usuario.
- V52: afinidades de gusto por uva y tipo.
- V53: código de motivo de las decisiones de publicación.
- V54–V55: cursores de los resúmenes de moderación y de "me gusta".
- V56: cursor del correo de actualización de términos.
- V57: motivo de suspensión de hasta 300 caracteres.
- V58: aviso de reconexión de la cuenta de pagos.
- V59: interruptores por tipo de push, su historial y resultados diarios de entrega.
- V60: anuncios del equipo.
- V61: índice de vinos inactivos para el listado del equipo.
- V62: contraseña elegida por su titular.
- V63: reembolsos rechazados.
- V64: añada probada en reseñas y cava.
- V65: canales push del dispositivo, retención de dispositivos y aviso que despierta el outbox.
- V66: señales de actividad y categoría REMINDERS.
- V67: motor de engagement e índice de zona horaria de usuarios.
- V68: reinicio único de `push_devices.last_seen_at`.
- V69: versión mínima de la app por plataforma y su historial de cambios.
- V70: puntos, premios, movimientos y registro de escaneos de etiquetas.
- V71: puntaje de cava con un decimal.
- V72–V73: bloqueo del inicio de sesión y eventos de seguridad de las cuentas.
- V74–V77: comisión configurable, términos 2026-10-29, roles sin uso eliminados e historial de pagos conservado al borrar la cuenta.
- V78, V80–V81: agente de redes sociales (días del vino, pilares, publicaciones, media y texto bilingüe); ver [Marketing en redes](../../modules/marketing/README.md#datos).
- V79: estadísticas de entrega de anuncios y el anuncio de cada recibo de push.
- V82: publicaciones por red, métricas diarias, cuentas conectadas con tokens cifrados, aprobación automática por pilar y registro de publicación.
- V83: pilares que se pueden apagar.
- V84: seis pilares refinados y `HUMOR` inactivo.
- V85: índices trigram de nombres de vinos y bodegas inactivos para la búsqueda tolerante a errores del equipo.
- V86: read models de búsqueda con filtros (`wine_catalog_filter_search`, `wine_grape_search`, `wine_grape_keys`) mantenidos por triggers.
- V87–V89: seguimientos, bio pública, visibilidad de la cava, test de gustos y ajustes manuales del paladar.
- V90–V93: búsqueda del catálogo sin acentos, embeddings de imágenes de etiquetas, feedback de escaneos, códigos de barras confirmados por miembros y reportes de calidad del catálogo.
- V94: briefs de pilares en lenguaje simple (solo datos).
- V95: Madagascar nombrado en lugar de su código ISO importado (solo datos).
- V96: agregados de puntaje de vinos recalculados desde las reseñas aprobadas (solo datos).
- V97: índices `(user_id, updated_at)` en reseñas y cava para el recálculo bajo demanda de afinidades de gusto.
- V98: nota del organizador como código de motivo en las inscripciones.
- V99: detalle opcional del rechazo de una publicación en redes.
- V100: índice de vinos con precio e índices de páginas de ranking que terminan en `id`.
- V101: motivo de la decisión sobre una solicitud de vino guardado como código (`review_reason_code`).
- V102: índices parciales por año de fundación de bodegas para el orden del admin.
- V103: agregados de puntaje de vinos que V96 no seleccionó, recalculados (solo datos).
- V104: índices de nombre para un orden de búsqueda retirado; V105 los borra (sin cambio neto de esquema).
- V106: altitud promedio de viñedo por región (`average_altitude_m`), sembrada para las regiones con un promedio citado.
- V107: sugerencias de catálogo de la IA (`wine_catalog_suggestions`) para uvas, región o país faltantes, sujetas a revisión.
- V108: composición de uvas con porcentajes (`grape_composition`) y rango de altitud del viñedo del vino.
- V109: sugerencias verificadas con fuentes (`sources`), composición y altitud propuestas y el campo `ALTITUDE`; borra las pendientes sin fuente.
- V110: rango de altitud de viñedo por región (mínima, máxima, típica y fuentes).
- V111: rangos de altitud revisados para 425 regiones, aplicados por id de región de producción (solo datos).

Fuentes: `backend/src/main/resources/db/migration/`. Los índices y presupuestos
SQL se explican en [rendimiento de consultas](../data/query-performance.md).
La dirección de dependencias de código se describe en el
[UML de dominio](domain-class-model.md) y el [mapa del sistema](system-map.md).

## Control de sesión y efectos externos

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

[Ver diagrama de «Control de sesión y efectos externos» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-1f72df54a46a.svg)

EXTERNAL_EFFECTS no lleva FK al recurso de negocio: debe sobrevivir a su eliminación para limpiar referencias externas.

## Recibos de soporte público (V20)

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

[Ver diagrama de «Recibos de soporte público (V20)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-a9b32279674a.svg)

`support_request_receipts` no tiene FK: visitantes sin cuenta pueden escribir a soporte. Guarda solo el UUID de la consulta, el `content_hash` SHA-256 de 64 caracteres y `created_at`, indexado para el vencimiento a los 30 días; nunca un nombre, un email ni el mensaje. El mensaje viaja como un trabajo de `external_effects` con la clave `support:<UUID>`, una clave lógica y no una FK, así la entrega puede borrar el trabajo mientras el recibo sigue deduplicando. V20 agrega también el índice parcial `idx_support_outbox_expiry` sobre `external_effects(created_at) WHERE kind = 'SUPPORT_REQUEST'`. Ver [consultas públicas de soporte](../data/database-model.md#consultas-públicas-de-soporte).

## Evidencia contractual

V21 incorpora `legal_documents` y `user_legal_acceptances`. La relación con
`users` elimina evidencia al borrar definitivamente la cuenta. Una FK compuesta
vincula cada aceptación con versión, revisión, idioma y huella exactos; la clave
cuenta/tipo/revisión impide duplicados. No se infieren aceptaciones históricas.

[DER, índices, triggers y semántica de revisión](../../modules/legal/architecture.md#modelo-relacional).

## Comunidad y evidencia privada (V24)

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

[Ver diagrama de «Comunidad y evidencia privada (V24)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-7599bd3b8e12.svg)

El par de bloqueo es único y no permite autobloqueo. La unicidad parcial de denuncia comprende `(reporter_id, target_type, target_id)` en OPEN/IN_REVIEW. `target_id` es polimórfico, sin FK: eliminar contenido no elimina la evidencia del caso. Las tres relaciones opcionales de usuarios a denuncias corresponden a FKs distintas, con ON DELETE SET NULL; los bloqueos usan CASCADE.

## Decisiones de publicación (V26)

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

[Ver diagrama de «Decisiones de publicación (V26)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-63c344d89ff6.svg)

`target_type/target_id` identifica una reseña o comentario sin FK para preservar la decisión tras el borrado del contenido. La purga horaria elimina decisiones vencidas a los 90 días; los estados actuales se guardan en `reviews.publication_status` y `review_comments.publication_status`. V53 agrega `reason_code` opcional, con CHECK OFFENSIVE, SPAM, OFF_TOPIC, PERSONAL_DATA u OTHER.

## Inventario y presupuestos de imágenes (V27)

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

[Ver diagrama de «Inventario y presupuestos de imágenes (V27)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-d0ebb4f60963.svg)

Estas tablas no definen FKs a usuarios/eventos/rutas. Los owners y URLs se
revalidan en adapters para conservar limpieza durable después de cascadas o
rollback. PK/constraints/índices provienen de `V27__managed_image_storage.sql`.
[Inventario y presupuestos](../data/database-model.md#inventario-y-presupuestos-de-imágenes-v27).

## Pagos online (V29–V38)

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

[Ver diagrama de «Pagos online (V29–V38)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-5a97fb37e649.svg)

Solo las FKs a `users` de cuentas e intentos de conexión usan cascade; intentos
de checkout, observaciones e intentos de reembolso conservan el historial
financiero sin cascade. `(registration_id, provider, environment)` y
`(provider, environment, provider_reference)` son únicos en los intentos de
checkout; `idx_payment_one_credit` permite una sola observación acreditada por
intento. `environment` es `SANDBOX` o `LIVE_PILOT` (V33). V58 agrega
`reconnect_notified_for` y V63, el estado REJECTED con `rejection_reason` y
`rejections`. PK/constraints/índices provienen de `V29`–`V38`, `V58` y `V63`. [Datos de pagos](../data/database-model.md).

## Notificaciones y push (V42–V68)

### Preferencias, consentimiento y supresiones (V42–V43)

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

[Ver diagrama de «Preferencias, consentimiento y supresiones (V42–V43)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-9b8441edb199.svg)

Las FKs a usuario son CASCADE. `notification_preferences` tiene PK compuesta `(user_id, category, channel)`; el CHECK de categoría admite EVENTS_NEARBY, COMMUNITY, RECOMMENDATIONS, NEWSLETTER y, desde V66, REMINDERS; el de canal, EMAIL o PUSH. Una fila ausente equivale al valor por defecto. `marketing_consent_events` es de solo inserción: un trigger rechaza UPDATE; `source` admite WEB, MOBILE o EMAIL_UNSUBSCRIBE. `email_suppressions` no tiene FK: `address_hash` es el SHA-256 de la dirección normalizada y `reason` admite HARD_BOUNCE o COMPLAINT.

### Dispositivos y entregas push (V46–V68)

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

[Ver diagrama de «Dispositivos y entregas push (V46–V68)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-5be85e9231b7.svg)

Las FKs a usuario son CASCADE. `platform` admite IOS o ANDROID y `locale`, es o en. PK compuestas: envío `(dedupe_key, user_id)`, apertura `(user_id, ref)` y resultado diario `(day, notification_type, outcome)`. `push_receipts.token` es texto, sin FK al dispositivo; V59 agrega su `notification_type` opcional. V51 indexa `push_sends(user_id, category, sent_at)`. V65 agrega `channels` y el índice de `last_seen_at` que usa la retención de 120 días; V68 reinicia `last_seen_at` una sola vez. `push_delivery_outcomes` cuenta por tipo, resultado y día UTC, sin FKs.

### Interruptores por tipo de push (V59)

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

[Ver diagrama de «Interruptores por tipo de push (V59)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-87268c486537.svg)

Ambas FKs a usuario son SET NULL. Un tipo sin fila en `push_type_switches` está activo. `push_type_switch_changes` es el historial de cambios: `notification_type` es texto sin FK al interruptor, y `changed_by_email` conserva el autor después del borrado de la cuenta.

### Anuncios y resúmenes (V49, V56, V60)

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

[Ver diagrama de «Anuncios y resúmenes (V49, V56, V60)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-3a7ecdb819d5.svg)

`organizer_push_digests` tiene FKs CASCADE a evento y organizador, contadores con CHECK no negativo y se borra al enviarse. `announcements` registra cada envío del equipo y es el cursor de su entrega por lotes (`last_user_id`, `completed_at`): `kind` admite NEWS o SERVICE, un CHECK exige al menos un canal y al menos un título. `audience_region_id` y `audience_country_id` no tienen FK; `sent_by` es SET NULL y `sent_by_email` conserva el autor. `legal_terms_announcements` no tiene FKs: una fila por revisión de aceptación guarda el cursor del correo de actualización de términos.

### Estadísticas de entrega de anuncios (V79)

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

[Ver diagrama de «Estadísticas de entrega de anuncios (V79)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-3b8a456da8f7.svg)

`announcement_delivery_stats` guarda una fila de contadores por anuncio, creada por su primer conteo; cada contador es `bigint NOT NULL DEFAULT 0` y cambia con un incremento atómico. Su PK es también la FK a `announcements` con CASCADE. Los anuncios enviados antes de V79 no tienen fila, que se lee como cero. V79 agrega también `push_receipts.announcement_id` sin FK, así un recibo no entregado que se lee después cuenta contra su anuncio; los demás tickets no lo tienen.

## Áreas de eventos cercanos (V50)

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

[Ver diagrama de «Áreas de eventos cercanos (V50)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-0d07022dfb95.svg)

Ambas FKs son CASCADE. Un CHECK exige región o coordenadas, nunca ambas; las coordenadas son `numeric(4,1)`, redondeadas a 0,1°, con CHECK de rango. Hay índices parciales sobre `region_id` y sobre la ubicación.

## Engagement y actividad (V52, V66–V67)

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

[Ver diagrama de «Engagement y actividad (V52, V66–V67)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-87a111131e72.svg)

Todas las FKs a usuario son CASCADE. `user_taste_affinities` tiene PK `(user_id, kind, value)`, `kind` GRAPE o TYPE, `score` entre 0 y 5 y `rated_wines` positivo. `content_views` tiene PK `(user_id, kind, entity_id, view_day)`; `kind` admite WINE, ROUTE, EVENT o WINERY y `entity_id` es polimórfico, sin FK. `app_opens` tiene PK `(user_id, opened_at)` y `engagement_sends`, `(user_id, dedupe_key)`. `engagement_planner_lease` no tiene FKs: su única fila `planner` coordina el planificador entre instancias. V67 agrega `idx_users_timezone_id (timezone, id)`.

## Cursores de resúmenes (V54–V55)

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

[Ver diagrama de «Cursores de resúmenes (V54–V55)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-8501fce73e74.svg)

Sin FKs; la migración inserta las filas iniciales. `moderation_digest_cursor` tiene una única fila (CHECK `id = 1`); `review_like_summary_cursor`, una por `cadence` DAILY o WEEKLY.

## Versiones mínimas de la app (V69)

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

[Ver diagrama de «Versiones mínimas de la app (V69)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-0cc49c7565e6.svg)

Ambas FKs a usuario son SET NULL. `platform` admite IOS o ANDROID. Una plataforma sin fila, o con `minimum_version` NULL, no tiene mínima; la fila se crea con el primer cambio. Un CHECK limita `minimum_version` a `mayor.menor.parche`, de uno a cuatro dígitos por parte. `app_minimum_version_changes` es el historial de cambios: `platform` es texto sin FK a la fila actual, y `changed_by_email` conserva el autor después del borrado de la cuenta. Índices: `app_minimum_version_changes(changed_at DESC)` y los parciales de `updated_by` y `changed_by`.

## Puntos y sellos (V70)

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

[Ver diagrama de «Puntos y sellos (V70)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-1a9599b88f1a.svg)

Las tres tablas son del módulo de gamificación y se borran en cascada con el usuario, así el borrado definitivo de la cuenta elimina los puntos de la persona. `user_points` es el estado de la persona: `points` (CHECK `>= 0`), los niveles actual, máximo alcanzado y máximo celebrado (`BROTE` por defecto) y si ya vio la tarjeta de bienvenida. `user_point_awards` no tiene PK: la restricción única `(user_id, source, source_key)` otorga cada premio una sola vez (CHECK `points > 0`), y una revocación pone `active = false` y `revoked_at`. `user_point_movements` es el registro de asientos con signo (CHECK `points <> 0`; las revocaciones son asientos negativos), indexado por `(user_id, created_at DESC)`. `subject_type` y `subject_id` nombran el vino o el evento que dio los puntos, sin FK. V70 completa premios y movimientos desde los datos existentes. Ver [puntos y sellos](../../modules/gamification/README.md).

## Escaneo de etiquetas (V70, V91–V93)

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

[Ver diagrama de «Escaneo de etiquetas (V70, V91–V93)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-71a6073c1b1e.svg)

`wine_label_scans` (V70) registra cada escaneo de un miembro: `user_id` es cascade, `wine_id` (el vino encontrado) usa SET NULL y `outcome` es EXACT_MATCH, POSSIBLE_MATCHES o NO_MATCH según la aplicación, sin CHECK; hay índices por `(user_id, scanned_at DESC)` y el parcial por `wine_id`. V92 agrega el código de barras leído con el escaneo y el último veredicto del miembro: `feedback` (CHECK CONFIRMED, CORRECTED o NOT_IN_CATALOG), `feedback_wine_id` (SET NULL, indexado) y `feedback_at`. `wine_barcode_confirmations` (V92) guarda una confirmación por miembro y código (PK `(barcode, user_id)`, gana la última), con ambas FK en CASCADE e índices por `wine_id` y `user_id`. `wine_image_embeddings` (V91) guarda un embedding de imagen cuantizado por vino cuya etiqueta aloja Vinnot (CASCADE; un CHECK exige `dimensions > 0` y un `embedding` de exactamente `dimensions` bytes). V93 permite que `community_reports` apunte a un `WINE` con el motivo `CATALOG_QUALITY`, `reporter_id` NULL y el nuevo `related_target_id` (el vino que eligió el miembro, sin FK); el índice único parcial `community_report_open_catalog_pair` admite un reporte abierto por par de vinos en cualquier sentido. Ver [escaneo de etiquetas](../data/database-model.md#escaneo-de-etiquetas-v90v93).

## Seguridad de la cuenta (V72–V73)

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

[Ver diagrama de «Seguridad de la cuenta (V72–V73)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-942854f2ecd6.svg)

V72 agrega a `users` el bloqueo temporal del inicio de sesión: `failed_login_attempts` (`NOT NULL`, 0 por defecto, CHECK `>= 0`) y el opcional `login_locked_until`. `security_events` (V73) es la auditoría de seguridad de las cuentas: `user_id` usa SET NULL (un inicio de sesión fallido con un identificador desconocido no lo tiene), `event_type` tiene un CHECK sobre doce tipos, e `ip_address` (45) y `user_agent` (256) son opcionales. Hay índices por `(user_id, created_at)` y por `created_at` para la purga diaria de las filas de más de 180 días. Ver [`security_events`](../data/database-model.md#security_events-v73).

## Agente de redes sociales (V78, V80–V81, V94, V99)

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

[Ver diagrama de «Agente de redes sociales (V78, V80–V81, V94, V99)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-b47bf77e6d75.svg)

Estas tablas son del módulo de marketing. `wine_days` es el calendario de días del vino que carga V78: `kind` tiene CHECK (GRAPE, STYLE, PROFESSION, NATIONAL, GENERIC), `priority` va de 1 a 3 y `date_rule` resuelve la fecha de cada año. `content_pillars` guarda los temas de las publicaciones: `weight` tiene CHECK `>= 1`, `sort_order` es único, V81 agrega `brief_en` (`NOT NULL` después de completarlo) y V94 reescribe ambos briefs en lenguaje simple (solo datos). `social_posts` tiene una fila por turno (`scheduled_for` es único) y CHECK de `status` (DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, SCHEDULED, PUBLISHED, FAILED). Las FK a pilar y a día del vino no tienen acción de borrado; `reviewed_by` y `edited_by` usan SET NULL. V80 agrega `media`, V81 guarda el texto en español e inglés en `copy` (desde entonces `language` no se usa) y V82 agrega `publishing`. Desde V99 un rechazo guarda un código predefinido en `review_reason` y, solo para OTHER, un detalle opcional de hasta 500 caracteres (validado por la aplicación) en `review_reason_detail`; los rechazos anteriores conservan su texto escrito en `review_reason`. Hay índices por `(status, scheduled_for)`, `pillar_code`, `wine_day_code`, `reviewed_by` y `edited_by`. Ver [marketing en redes](../../modules/marketing/README.md#datos).

## Publicación en redes (V82–V84)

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

[Ver diagrama de «Publicación en redes (V82–V84)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-5fdf7a8bfdbf.svg)

Las FKs `social_publications.post_id` y `social_post_metrics.publication_id` son `ON DELETE CASCADE`. `social_publications` tiene una fila por publicación y red (UNIQUE `post_id, network`, que también indexa la FK) e índices por `status` y `published_at`; CHECK de `network` (INSTAGRAM, FACEBOOK, THREADS, TIKTOK) y de `status` (QUEUED, PUBLISHING, PUBLISHED, DRAFT_SENT, FAILED). `social_post_metrics` guarda una foto por publicación y día (PK `publication_id, captured_on`); una métrica nula es una que la red no da. `social_accounts` tiene una fila por red conectada con OAuth (Threads y TikTok), CHECK de `network` y de `status` (CONNECTED, REFRESH_FAILED); los tokens se guardan cifrados con AES-256-GCM, `connected_by` es el id del administrador sin FK y `refresh_claimed_until` es el lease de renovación. V82 agrega `content_pillars.auto_approve` (`false`) y `social_posts.publishing` (JSONB `{startedAt, finishedAt, error}`, nulo hasta empezar); V83 agrega `content_pillars.active` (`true`); V84 inserta los pilares `TERROIR`, `WINEMAKING`, `HISTORY`, `REGION`, `TASTING` y `SERVICE`, reescribe los briefs de `QUIZ` y `CURIOUS_FACT` y apaga `HUMOR`. Las tres migraciones son aditivas.

## Social y perfil de gustos (V87–V89)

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

[Ver diagrama de «Social y perfil de gustos (V87–V89)» completo](https://images.vinnot.com/docs/diagrams/v1/es/backend-diagrams-relational-model-70494a1e7e66.svg)

Las tres tablas son del módulo de comunidad y referencian `users` con `ON DELETE CASCADE`. `user_follows` (V87) guarda un seguimiento asimétrico, sin aprobación: la PK `(follower_id, followee_id)` impide repetirlo, un CHECK impide seguirse a uno mismo, la PK sirve para «a quién sigo» e `idx_user_follows_followee (followee_id, created_at DESC)` para «quién me sigue», del más reciente al más antiguo. Un bloqueo de `user_blocks` ([Comunidad y evidencia privada](#comunidad-y-evidencia-privada-v24)) borra los seguimientos del par en ambos sentidos en la misma transacción; es una regla del caso de uso, no una FK. `user_taste_quiz` (V88) tiene una fila por miembro: `status` COMPLETED o SKIPPED y `answers` (objeto de clave de pregunta a clave de opción) presente si y solo si es COMPLETED, ambos con CHECK; sin fila, el test está pendiente. `user_taste_adjustments` (V89) guarda el puntaje manual del paladar, uno por miembro y rasgo: PK `(user_id, trait)`, CHECK de `trait` (ACIDITY, BODY, TANNIN o SWEETNESS) y de `score` (0 a 100); sin fila, el rasgo muestra su valor calculado. El perfil combina estas tablas con `user_taste_affinities` ([Engagement y actividad](#engagement-y-actividad-v52-v66v67)) y con los perfiles IA de los vinos; ese cálculo no se persiste. La semilla del test solo llega al perfil de su dueño: los demás miembros ven los rasgos de los vinos puntuados y los ajustes manuales, nunca las respuestas del test ni su semilla (#556). Antes de leer un perfil, las sugerencias o el estado del test, cada miembro involucrado recalcula sus filas de `user_taste_affinities` solo cuando una de sus reseñas o entradas de cava cambió después de `computed_at` (los índices de V97 resuelven esa verificación); el porcentaje de afinidad entre quien mira y otro miembro se calcula en cada lectura y nunca se guarda. Las tres migraciones son aditivas.
