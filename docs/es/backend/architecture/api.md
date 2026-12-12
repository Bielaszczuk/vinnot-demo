# Catálogo completo de API HTTP

## Alcance y fuente de verdad

La API Spring Boot se publica bajo el context path `/api`. En local la base es
`http://localhost:8080/api`; el entorno de desarrollo usa
`https://api-dev.vinnot.com/api` y producción `https://api.vinnot.com/api`. Swagger UI y OpenAPI están disponibles, cuando
el perfil los habilita, en `/swagger-ui.html` y `/api-docs` relativos a esa base.
El navegador pide usuario y contraseña: el email y la contraseña de una cuenta
ADMIN de Vinnot activa y verificada.

Este catálogo se verificó contra los `@RequestMapping`, mappings de método y
`@PreAuthorize` de los controllers. Los records de request y response del código
siguen siendo la fuente de verdad campo por campo.

## Convenciones

Contacto público: `POST /support/requests` recibe una consulta con UUID idempotente y devuelve 202; no expone lecturas ni requiere sesión. Categorías, errores y retención: [support](../../modules/support/architecture.md).

- JSON en operaciones normales; `multipart/form-data` para avatar, escaneo,
  imagen de etiqueta y submission.
- `GET` consulta; `POST` crea o ejecuta una acción; `PATCH` modifica campos/estado;
  `DELETE` elimina o cancela. La semántica de `PUT` se define por cada DTO/handler:
  partner admite campos opcionales y aplica una actualización parcial.
- El JWT se envía como `Authorization: Bearer <access-token>`.
- Los identificadores son UUID salvo catálogos de referencia.
- Fechas de dominio se transportan en ISO-8601 y se almacenan como instantes.
- Listados paginados usan `page` basado en cero y `size`; filtros adicionales se
  describen en cada caso de uso.
- `X-Request-ID` se acepta o genera y se devuelve para correlación.
- Rate limiting expone `X-RateLimit-Limit`, `X-RateLimit-Remaining` y, al
  bloquear, `Retry-After`.

Los límites de paginación, bytes, dimensiones y timeouts de transporte se
describen en [protección de recursos](resource-protection.md). Las consultas
basadas en `PageQuery` rechazan tamaños superiores a 200 y offsets que
desbordan; las políticas públicas más estrictas conservan sus límites.

## Leyenda de acceso

| Marca | Acceso |
|---|---|
| Público | No requiere sesión |
| Usuario | Requiere identidad autenticada |
| Autoridad | Requiere la autoridad indicada o la regla de ownership |
| Admin | Requiere rol `ADMIN` |

La exigencia de sesión de `GET /wines/**`, `/wineries/**`, `/events/**` y
`/wine-routes/**` se define en `SecurityConfig`. Las annotations de método
refuerzan escrituras y ownership. `/wines/submissions/**` se declara antes de la
regla del catálogo; ambos circuitos requieren sesión.

## Autenticación — `/auth`

El adapter de navegador añade POST `/auth/web/login`, `/auth/web/social`,
`/auth/web/refresh` y `/auth/web/logout`: exige Origin autorizado y
`X-Vinnot-Web-Session: 1`; refresh sólo se devuelve como cookie HttpOnly, nunca
en JSON. Logout devuelve 204. Refresh sin cookie ni credencial legacy devuelve
204 sin body ni Set-Cookie (arranque anónimo normal); con sesión válida devuelve
access/tokenType/expiresIn/user y rota la cookie. Una credencial presente inválida
sigue fallando con 422 INVALID_TOKEN; no se considera ausencia. Cuando el token ya
no puede renovar nunca (desconocido, vencido, terminado por cierre de sesión, cambio
de contraseña o una versión de sesión más nueva, o una cuenta desactivada, bloqueada
o sin verificar, con ese código en su lugar) la respuesta además expira la cookie,
así las cargas anónimas dejan de reintentarla; un token rotado todavía vigente, que
puede ser una renovación paralela que perdió la carrera, conserva la cookie, igual
que un token terminado enviado en el cuerpo heredado y no como cookie. Login/social devuelven access/tokenType/expiresIn/user.
POST `/auth/reauthenticate` requiere sesión y una credencial (contraseña o
token reciente de Google/Apple vinculado), devuelve `{proof}` de cinco minutos
para `X-Admin-Reauthentication`. Véase
[contrato de identidad](authentication-and-identity.md).

| Método | Ruta | Acceso | Resultado |
|---|---|---|---|
| `POST` | `/auth/register` | Público | Registra credenciales y dispara verificación |
| `POST` | `/auth/login` | Público | Sesión canónica con access/refresh token y expiración |
| `POST` | `/auth/social` | Público | Verifica Google/Apple/Facebook y vincula o crea identidad |
| `POST` | `/auth/refresh` | Público con refresh token | Rota refresh token y emite sesión nueva |
| `POST` | `/auth/logout` | Público con refresh token | Revoca el refresh presentado; un `pushToken` opcional olvida este dispositivo para la cuenta de la sesión aunque la sesión haya vencido, o solo ese token exacto cuando el refresh token es desconocido |
| `GET` | `/auth/me` | Usuario | Usuario autenticado actual; `hasPassword` indica si la contraseña la eligió su titular |
| `POST` | `/auth/forgot-password` | Público | Solicita email de recuperación sin enumerar cuentas |
| `POST` | `/auth/reset-password/validate` | Público | Valida un token sin consumirlo |
| `POST` | `/auth/reset-password` | Público | Consume token y reemplaza contraseña |
| `POST` | `/auth/verify-email` | Público | Consume token de verificación |
| `POST` | `/auth/resend-verification` | Público | Reenvía verificación con política de cuota |
| `POST` | `/auth/email-change/confirm` | Público | Confirma el cambio de email pendiente |

Recuperar contraseña, restablecerla, verificar el email y reenviar la
verificación responden `{"code", "message"}`. Los clientes muestran su propio
texto según `code` (`PASSWORD_RESET_LINK_SENT`, `PASSWORD_RESET`,
`EMAIL_VERIFIED`, `VERIFICATION_EMAIL_SENT`); `message` es solo un texto de
respaldo en inglés.

`expiresIn` representa milisegundos de vida del access token. Login credential y
social devuelven el mismo `AuthSessionResponse`. Una cuenta desactivada requiere
confirmación explícita de reactivación; logout no invalida retroactivamente un
access JWT ya firmado.

## Usuarios — `/users`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/users` | Admin | Listado paginado legado de usuarios |
| `GET` | `/users/{id}` | Admin | Detalle privado legado |
| `GET` | `/users/{userId}/stats` | Admin | Estadísticas de un usuario |
| `GET` | `/users/me/stats` | Usuario | Estadísticas del usuario actual |
| `GET` | `/users/me/notification-preferences` | Usuario | Preferencias de notificaciones y consentimiento de marketing; cada categoría indica también `emailAvailable` y `pushAvailable` |
| `PUT` | `/users/me/notification-preferences` | Usuario | Cambiar elecciones de notificaciones y consentimiento de marketing |
| `PUT` | `/users/me/push-devices` | Usuario | Registrar o renovar el token Expo push de este dispositivo `{token, platform: IOS\|ANDROID, locale: es\|en, channels?: boolean}` (204). Se llama en cada arranque en frío; los dispositivos sin registrar durante 120 días se eliminan. `channels: true` indica que la app creó los canales de Android por categoría, así los push los usan en lugar de `default` |
| `DELETE` | `/users/me/push-devices` | Usuario | Dar de baja este dispositivo `{token}` (204) |
| `GET` | `/users/me/event-area` | Usuario | Zona de "eventos cerca tuyo" `{kind: REGION\|APPROXIMATE, regionId, regionName}`; nunca una ubicación (204 si no hay) |
| `PUT` | `/users/me/event-area` | Usuario | Definir la zona: `{regionId}` de `/regions`, o `{latitude, longitude}` redondeadas en el servidor a 0,1° (~11 km) (204; 400 si vienen ambas o ninguna, 404 región desconocida) |
| `DELETE` | `/users/me/event-area` | Usuario | Dejar de recibir "eventos cerca tuyo" (204) |
| `POST` | `/users/me/activity/views` | Usuario | Registrar que abrió un detalle `{kind: WINE\|ROUTE\|EVENT\|WINERY, id}` (204; 400 si `kind` o `id` no son válidos; 404, sin guardar nada, si ningún contenido de ese tipo tiene el `id`). Ver [actividad](../../modules/activity/README.md) |
| `POST` | `/users/me/activity/app-open` | Usuario | Registrar una apertura de la app, cuerpo `{}` opcional (204; el servidor guarda como mucho una cada 30 minutos por usuario) |
| `POST` | `/users/me/push-opens` | Usuario | Registrar que abrió un push `{ref, type}`: `ref` es la clave del push (máximo 180 caracteres), `type` un `NotificationType` (204; una vez por `ref`; cuenta también como apertura de la app; 400 si falta `ref` o el tipo no existe) |
| `GET` | `/users/me/points` | Usuario | Puntos y sello: `{points, tier, nextTier, nextTierAt, tierFloor, todayEarned, dailyCap, pendingCelebration, showWelcome, recent}`; `recent` son los últimos 20 movimientos `{id, source, points, createdAt, label}` (revocaciones en negativo). Ver [puntos y sellos](../../modules/gamification/README.md) |
| `POST` | `/users/me/points/celebrations` | Usuario | `{tier}` marca ese nivel y los inferiores como celebrados; `{welcome: true}` descarta la tarjeta de bienvenida (204) |
| `POST` | `/notifications/unsubscribe?token=` | Público (token firmado) | Baja de un clic de una categoría promocional |
| `PATCH` | `/users/me` | Usuario | Username, nombre (un nombre en blanco cuando la cuenta ya tiene uno responde 400 `FIRST_NAME_REQUIRED`) y datos editables de perfil, más los campos sociales opcionales `bio` (como máximo 160 caracteres, 400 `BIO_TOO_LONG`) y `cellarVisibility` (`PUBLIC`, `FOLLOWERS` o `PRIVATE`, 400 `INVALID_CELLAR_VISIBILITY`) |
| `PATCH` | `/users/me/preferences` | Usuario | Guarda `preferredLanguage` (`es`/`en`) y `timezone` IANA; los campos omitidos se conservan |
| `POST` | `/users/me/onboarding` | Usuario | Completa/omite setup inicial de cuenta social |
| `POST` | `/users/me/avatar` | Usuario, multipart | Valida y guarda avatar |
| `POST` | `/users/me/change-password` | Usuario | Exige contraseña actual válida y una nueva contraseña de 8–100 caracteres |
| `POST` | `/users/me/email-change` | Usuario | Solicita verificación de un nuevo email |
| `GET` | `/users/{id}/profile` | Usuario | Perfil público deliberadamente limitado con los campos sociales `bio`, `tier`, `followersCount`, `followingCount`, `reviewsCount`, `cellarCount` (`null` si la cava está oculta para quien mira), `cellarVisible`, `following`, `followsYou`, `affinityPercent`, `tasteWheel` y `tasteTraits` (los valores del test de gustos solo en el perfil propio); sin `roles`, correo ni teléfono; 404 para una cuenta inexistente o inactiva o un bloqueo en cualquier sentido. Reglas de cada campo: [usuarios](../../modules/users/architecture.md) |
| `GET` | `/users/{userId}/reviews` | Usuario | Reseñas aprobadas del miembro (`UserReviewResponse`), las más nuevas primero; `page`, `size` (como máximo 50) |
| `GET` | `/users/{userId}/cellar` | Usuario | Cava del miembro (`PublicCellarWineResponse` `{id, wine, vintage, rating, addedAt}`), lo más nuevo primero; `page`, `size` (como máximo 50); 403 `CELLAR_NOT_VISIBLE` si la configuración del dueño la oculta |
| `GET` | `/users/me/taste-quiz` | Usuario | Quiz de gusto propio envuelto como `{data, timestamp}`: `{status, answers, shouldPrompt}` |
| `PUT` | `/users/me/taste-quiz` | Usuario | Cuerpo `{answers}` con una opción para cada una de las cinco preguntas (204; repetirlo sobrescribe; 400 `INVALID_TASTE_QUIZ`) |
| `POST` | `/users/me/taste-quiz/skip` | Usuario | Registra `SKIPPED` solo si todavía no hay quiz (204) |
| `PUT` | `/users/me/taste-traits` | Usuario | Cuerpo `{structure}`: una clave de rasgo con un puntaje entero de 0 a 100, o `null` para borrarlo; los rasgos omitidos se conservan (204; 400 `INVALID_TASTE_ADJUSTMENT`) |
| `DELETE` | `/users/me/taste-traits` | Usuario | Borra todos los valores manuales de rasgos propios (204, idempotente) |
| `DELETE` | `/users/me` | Usuario | Desactivación reversible y revocación de refresh tokens |
| `DELETE` | `/users/me/permanent` | Usuario | Borra la cuenta; si existe identidad Apple vinculada exige `appleAuthorizationCode` y `appleClientId`, revoca Apple y luego elimina |

Email y avatar no se cambian por el `PATCH` genérico. La documentación completa
del ciclo está en [identidad](authentication-and-identity.md). Las reseñas y la cava de un
miembro, el quiz de gusto y los rasgos de gusto los sirve el módulo de comunidad; sus reglas están en
[comunidad](../../modules/community/architecture.md).

## Vinos — `/wines`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/wines` | Usuario | Búsqueda principal, criterios efectivos y paginación |
| `GET` | `/wines/search` | Usuario | Alias de búsqueda con el mismo caso de uso |
| `GET` | `/wines/{id}` | Usuario | Detalle enriquecido de vino; `foodPairingLanguage` indica el idioma del `foodPairing` de texto libre (`"es"` o `null`) y `profileOverview` trae los maridajes por idioma. #568 suma `grapeComposition: [{grape, percent\|null}]\|null` (de mayor a menor porcentaje; `grapes` conserva los mismos nombres) y `vineyardAltitudeMinMeters`/`vineyardAltitudeMaxMeters` de los viñedos propios del vino (nullable); `GET /admin/wines/{id}` responde los mismos campos |
| `GET` | `/wines/highlights` | Usuario | Lista acotada: promedio DESC, reseñas DESC, ID ASC; limit 4 por defecto, máximo 10 |
| `GET` | `/wines/featured` | Usuario | Destacados paginados, ID ASC |
| `GET` | `/wines/top-rated` | Usuario | Mejor puntuados: promedio DESC, ID ASC |
| `GET` | `/wines/recent` | Usuario | Incorporaciones recientes: creación DESC, ID ASC |
| `GET` | `/wines/popular` | Usuario | Ranking de popularidad: reseñas DESC, promedio DESC, ID ASC |
| `GET` | `/wines/recommended` | Usuario | Recomendaciones actuales: destacados primero, promedio DESC, reseñas DESC, ID ASC |
| `GET` | `/wines/{id}/similar` | Usuario | Vinos similares al detalle |
| `POST` | `/wines` | `WINE_CREATE` | Crea vino y devuelve ID/mensaje; `vintage` desde 1900 (una anterior responde 400 `INVALID_VINTAGE` con `details[0].field` = `vintage`; después de 2100, 400 `E1001`); mismas reglas en `POST /admin/wines` |
| `PATCH` | `/wines/{id}` | `WINE_UPDATE` | Actualización parcial; mismas reglas de `vintage`, aplicadas solo cuando el pedido cambia la añada guardada, así un vino guardado antes de 1900 se sigue guardando si se reenvía su añada sin cambios; mismas reglas en `PATCH /admin/wines/{id}` |
| `DELETE` | `/wines/{id}` | `WINE_DELETE` | Borrado físico por `deleteById`; relaciones siguen las foreign keys de Flyway |
| `PATCH` | `/wines/{id}/toggle-featured` | `WINE_UPDATE` | Alterna destacado |
| `POST` | `/wines/scan` | Usuario, multipart | Reconoce etiqueta y rankea catálogo; `barcode` opcional; devuelve `scanId` |
| `POST` | `/wines/scans/{scanId}/feedback` | Usuario, JSON | Guarda el veredicto sobre uno de los escaneos propios; 204 |
| `POST` | `/wines/{id}/label-image` | Usuario, multipart | Completa imagen ausente tras validar identidad/seguridad |

Los criterios efectivos de búsqueda son texto, tipo, país, región, bodega y uva,
más los refinamientos opcionales `vintage` (exacta, de 1800 a 2100), `minPrice` y
`maxPrice` (cero o más, `minPrice` no mayor que `maxPrice`; el rango de precio del
vino tiene que llegar a `minPrice` y empezar en `maxPrice` o menos, así que los
vinos sin precio quedan afuera), `minRating` (de 0 a 5, promedio de puntuación
desde ese valor) y `featured` (`true` solo destacados, `false` solo los demás).
`sortBy` (`name`, `vintage`, `price` o `priceMin`, `priceMax`, `rating` o
`ratingAverage`, `created_at` o `createdAt`, sin distinguir mayúsculas) con
`sortDirection` (`asc`, por defecto, o `desc`) reemplaza el orden por defecto
(relevancia con texto, nombre sin texto); los empates siguen relevancia, después
nombre y después ID (un orden por fecha de alta sin texto desempata solo por ID),
y los vinos sin cosecha o sin precio van al final. Un valor
fuera de rango responde 422 `INVALID_SEARCH_RANGE`; un `sortBy` o `sortDirection`
desconocido responde 422 `INVALID_SEARCH_OPTION`. El handler pasa esos campos y
la página a searchAdvanced; la policy pública limita size a 20 y ventana a 500.
Un nombre de país o región que no coincide con ninguna referencia devuelve una
página vacía. `GET /wines` y `GET /wines/search` responden los campos habituales
de página más `totalExact`: los totales de búsqueda se cuentan solo hasta la
página leída, así que `totalItems` es un mínimo (o el tope de 500, o una
estimación estadística sin filtros) mientras `totalExact` es `false`, y el conteo
exacto cuando es `true` (se llegó a la última página dentro de la ventana). Los
clientes muestran un total no exacto como "más de". El read model combina vino/bodega y usa
containment primero cuando hay palabras de hasta tres caracteres. Véase
[búsqueda](../../modules/wines/architecture.md) y
[escaneo backend](../../modules/wines/architecture.md).

Contrato del escaneo de etiquetas ([UC-WIN-05](../../modules/wines/use-cases/uc-win-05-scan-label.md)):

| Operación | Contrato | Errores |
|---|---|---|
| `POST /wines/scan` | Partes `image`, `observedText` repetible y `barcode` opcional (8, 12, 13 o 14 dígitos con dígito verificador GS1 válido). Un código confirmado para un vino activo por al menos dos miembros, y por más miembros que cualquier otro vino, responde `EXACT_MATCH` sin IA. La respuesta `{outcome, confidence, wine, suggestions, candidates, extractedData, scanId}` trae `scanId` (`null` si el escaneo no se registró) | 400 `INVALID_LABEL_BARCODE`, `INVALID_LABEL_IMAGE`, `LABEL_IMAGE_RESOLUTION_TOO_LOW` (lado corto menor a 320 px o lado largo menor a 720 px), `LABEL_IMAGE_TOO_DARK`, `LABEL_IMAGE_TOO_BRIGHT`, `LABEL_IMAGE_OUT_OF_FOCUS`, `INVALID_LABEL_TEXT`; 429; 503 `IMAGE_PROCESSING_BUSY` (tras esperar hasta 2 s), `AI_CAPACITY_EXCEEDED` (tras esperar hasta 4 s), `LABEL_SCAN_TIMEOUT`, `LABEL_CATALOG_UNAVAILABLE`, `LABEL_RECOGNITION_UNAVAILABLE` |
| `POST /wines/scans/{scanId}/feedback` | Cuerpo `{"verdict": "CONFIRMED" \| "CORRECTED" \| "NOT_IN_CATALOG", "wineId": "<uuid o null>"}`. `wineId` es obligatorio para `CONFIRMED` y `CORRECTED` y debe ser `null` para `NOT_IN_CATALOG`; `CONFIRMED` debe nombrar la coincidencia exacta del escaneo. Enviarlo de nuevo reemplaza el veredicto anterior. Solo `CONFIRMED` registra la confirmación del código de barras; `CORRECTED` sobre una coincidencia exacta abre una denuncia de calidad de catálogo | 400 `INVALID_SCAN_FEEDBACK`; 404 `SCAN_NOT_FOUND` (escaneo inexistente o de otro miembro), `WINE_NOT_FOUND` (vino inexistente o inactivo) |

## Propuestas de vinos — `/wines/submissions`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/wines/submissions` | Usuario | Lista únicamente propuestas propias |
| `GET` | `/wines/submissions/{id}` | Usuario propietario | Detalle y estado propios |
| `POST` | `/wines/submissions` | Usuario, multipart | Propone vino desconocido con datos y, opcionalmente, la foto de la etiqueta (sin foto queda en revisión) |

El request exige `wineName`, `wineryName` e `image`; acepta tipo, uva, país,
región, vintage y otros datos opcionales. La respuesta puede indicar publicación
automática, duplicado vinculado o revisión humana. Rechazo y solicitud de
correcciones son decisiones posteriores del endpoint administrativo.

## Bodegas — `/wineries`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/wineries` | Usuario | Busca y pagina bodegas activas; `%`, `_` y `\` del texto coinciden literalmente |
| `GET` | `/wineries/{id}` | Usuario | Detalle con ubicación y métricas |
| `POST` | `/wineries` | `WINERY_CREATE` | Crea bodega |
| `PUT` | `/wineries/{id}` | `WINERY_UPDATE` | Actualiza datos completos soportados |
| `PATCH` | `/wineries/{id}/coordinates` | `WINERY_UPDATE` | Completa coordenadas faltantes |
| `DELETE` | `/wineries/{id}` | `WINERY_DELETE` | Elimina bodega |

La actualización de coordenadas es una operación focalizada y no reemplaza
coordenadas ya existentes de forma silenciosa.
El alta y la edición (acá y en `/admin/wineries`) responden 422 `COUNTRY_NOT_FOUND`
o `REGION_NOT_FOUND` ante un `countryId` o `regionId` desconocido, y 400
`INVALID_COORDINATES` cuando se envía solo una de latitud y longitud.

## Reseñas — `/wines/{wineId}/reviews`

| Método | Sufijo | Acceso | Propósito |
|---|---|---|---|
| `GET` | `` | Usuario | Reseñas aprobadas paginadas; el autor también ve sus pendientes/rechazadas |
| `GET` | `/mine` | Usuario | Devuelve sólo `hasReview` para la identidad autenticada |
| `POST` | `` | `REVIEW_CREATE` | Crea una única reseña por usuario/vino y la publica como `APPROVED`; `vintage` probada opcional |
| `PATCH` | `/{id}` | Autor o Admin | Modifica rating/título/comentario/añada; una reseña aprobada sigue `APPROVED` y una pendiente o rechazada vuelve a `PENDING` |
| `DELETE` | `/{id}` | `REVIEW_DELETE[_OWN]` | Elimina y recalcula métricas |
| `POST` | `/{id}/like` | Usuario | Crea like único; idempotente, responde `{message, liked, likesCount}` |
| `DELETE` | `/{id}/like` | Usuario | Quita like propio; idempotente, responde `{message, liked, likesCount}`; sin like propio, una reseña no aprobada o detrás de un bloqueo responde 404 |
| `GET` | `/{id}/comments` | Usuario | Lista comentarios aprobados; el autor también ve los propios pendientes/rechazados |
| `POST` | `/{id}/comments` | Usuario | Agrega comentario de 1–2000 caracteres, publicado como `APPROVED` |
| `DELETE` | `/{id}/comments/{commentId}` | Autor o moderador autorizado | Elimina comentario |

La añada probada es opcional en reseñas y entradas de cava. Las solicitudes aceptan
`vintage` (entero, `1800`–`2100`; el dominio además rechaza años posteriores al año
siguiente, `INVALID_VINTAGE`). En `PATCH`, un `vintage` omitido o `null` conserva el valor
guardado, `clearVintage: true` lo elimina (y prevalece sobre un `vintage` enviado) y
cualquier otro `vintage` lo reemplaza. `ReviewResponse` y `CellarWineResponse` exponen la
añada probada como `vintage` de primer nivel; el `wine.vintage` anidado sigue siendo la
añada del catálogo. Una reseña con añada la copia a la entrada de cava del autor junto con
rating y notas; una reseña sin añada no modifica la añada de la cava.

El `rating` de reseñas y de la cava va de `0.1` a `5.0` con un decimal como máximo; otra
escala u otro valor fuera de ese rango se rechaza. La sincronización de una reseña con la
cava conserva el decimal. Cada objeto de autor (`ReviewResponse.ReviewerInfo`, comentarios
y reseñas de administración) suma `badgeTier`, la clave del sello o `null` si la cuenta
está bloqueada o inactiva; se carga en lote por página.

## Comunidad — `/community`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `POST` | `/community/reports` | Usuario | Crea denuncia y devuelve comprobante privado; un objetivo `WINE` o el motivo `CATALOG_QUALITY` responden 422 `REPORT_NOT_ALLOWED` |
| `GET` | `/community/reports/mine` | Usuario | Casos del denunciante sin evidencia privada |
| `GET` | `/community/overview` | Usuario | Resumen de actividad propia |
| `GET` | `/community/blocks` | Usuario | Bloqueos realizados por el usuario |
| `PUT` | `/community/blocks/{userId}` | Usuario | Bloqueo idempotente |
| `DELETE` | `/community/blocks/{userId}` | Usuario | Desbloqueo idempotente |
| `PUT` | `/community/follows/{userId}` | Usuario | Seguir, idempotente (204); 400 `SELF_FOLLOW` para uno mismo; 404 para un miembro inexistente, inactivo o bloqueado |
| `DELETE` | `/community/follows/{userId}` | Usuario | Dejar de seguir, idempotente (204); 400 `SELF_FOLLOW` para uno mismo |
| `GET` | `/community/users/{userId}/followers` | Usuario | Seguidores (`FollowUserResponse` `{id, username, displayName, avatarUrl, tier, following}`), el seguimiento más nuevo primero, sin miembros bloqueados en cualquier sentido; `page`, `size` (como máximo 50) |
| `GET` | `/community/users/{userId}/following` | Usuario | Miembros que sigue el usuario, con la misma forma y reglas que los seguidores |
| `GET` | `/community/suggestions?size` | Usuario | Miembros para seguir (`SuggestedUserResponse` `{id, username, displayName, avatarUrl, tier, affinityPercent, reviewsCount}`); `size` de 1 a 20, 10 por defecto |
| `GET` | `/community/feed` | Usuario | Reseñas aprobadas de los miembros seguidos (`UserReviewResponse`), las más nuevas primero; `page`, `size` (como máximo 50) |

La publicación de reseñas y comentarios, el bloqueo, los seguimientos y la retención se definen en
[comunidad](../../modules/community/architecture.md). Bloquear no oculta eventos/rutas
ni modifica las reglas de eventos/rutas. Las lecturas funcionales requieren sesión. La edición de reseñas no se habilita por ser MODERATOR.

## Cava — `/cellar`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/cellar` | `CELLAR_MANAGE_OWN` | Cava actual con proyección de vinos |
| `GET` | `/cellar/user/{userId}` | Titular con `CELLAR_MANAGE_OWN` o `ADMIN` | Cava correspondiente al UUID indicado |
| `GET` | `/cellar/stats` | `CELLAR_MANAGE_OWN` | Métricas de la cava actual |
| `GET` | `/cellar/user/{userId}/stats` | Titular con `CELLAR_MANAGE_OWN` o `ADMIN` | Métricas correspondientes al UUID indicado |
| `POST` | `/cellar` | `CELLAR_MANAGE_OWN` | Agrega relación única usuario/vino; `vintage` probada opcional |
| `PATCH` | `/cellar/{id}` | Propietario | Rating personal (`0.1`–`5.0`, un decimal), precio, notas y `vintage` probada (`clearVintage` la elimina) |
| `DELETE` | `/cellar/{id}` | Propietario | Quita entrada |

## Eventos — `/events`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/events` | Usuario | Catálogo futuro por texto/tipo/ubicación |
| `GET` | `/events/{id}` | Usuario | Detalle; `publiclyVisible` indica si el evento tiene página pública (se publicó alguna vez y no es borrador); `organizerName` es el nombre visible de la cuenta organizadora (`null` si la cuenta ya no existe); `websiteUrl`, `contactEmail` y `contactPhone` son el contacto del organizador |
| `GET` | `/events/upcoming` | Usuario | Próximos eventos |
| `GET` | `/events/nearby` | Usuario | Busca por latitud, longitud y radio |
| `GET` | `/events/discovery` | Usuario | Cercanos o alternativas ordenadas por distancia |
| `GET` | `/events/my-events` | Usuario | Eventos organizados por la identidad actual |
| `POST` | `/events` | `EVENT_CREATE` | Crea evento con organizador del JWT |
| `PATCH` | `/events/{id}` | `EVENT_UPDATE[_OWN]` | Actualiza con ownership; pedir `CANCELLED` responde 400 `USE_CANCEL_ENDPOINT` |
| `PATCH` | `/events/{id}/publish` | `EVENT_UPDATE[_OWN]` | Publica |
| `PATCH` | `/events/{id}/cancel` | `EVENT_UPDATE[_OWN]` | Cancela; cuerpo opcional `{"reasonCode", "note"}` (`reason` se sigue leyendo como nombre anterior); un código desconocido responde 400 `E1001` con `details` por campo |
| `DELETE` | `/events/{id}` | `EVENT_DELETE[_OWN]` | Elimina/cancela según dominio |
| `GET` | `/events/{eventId}/registrations` | Organizador/Admin | Revisa solicitudes paginadas |
| `GET` | `/events/{eventId}/registrations/me` | Usuario | Registro activo propio, con el mismo `contactActionUrl` que devolvió la inscripción (`null` sin datos de contacto del evento) y `lastPaymentAttemptStatus` |
| `POST` | `/events/{eventId}/register` | Usuario | Solicita cupo para uno o más asistentes |
| `PATCH` | `/events/{eventId}/registrations/{registrationId}` | Organizador/Admin | Aprueba, rechaza, espera o valida pago; cuerpo `action`, `organizerNoteCode` opcional (motivo predefinido para `REJECT`/`WAITLIST`; si no, 400 `INVALID_ORGANIZER_NOTE_CODE`) y `organizerNote` de texto libre |
| `POST` | `/events/registrations/{registrationId}/confirm-attendance` | Propietario | Confirma reserva temporal |
| `POST` | `/events/registrations/{registrationId}/report-payment` | Propietario | Reporta transferencia/QR |
| `DELETE` | `/events/{eventId}/register` | Propietario | Cancela inscripción y libera cupo |
| `GET` | `/me/tickets` | Usuario | Entradas propias paginadas (`page`, `size`, default 20) |
| `GET` | `/me/tickets/{id}` | Usuario | Detalle de una entrada propia |

Las entradas y `/events/{eventId}/registrations/me` traen `lastPaymentAttemptStatus`, que admite `null`: el estado de Mercado Pago del último pago observado de la inscripción (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`, `REFUNDED`, `CHARGED_BACK`, `IN_MEDIATION`). El pago acreditado gana sobre un duplicado rechazado posterior; `null` significa que no se observó ningún pago. Una tarjeta rechazada deja la inscripción en `AWAITING_PAYMENT`/`PENDING` con `lastPaymentAttemptStatus: "REJECTED"`, así los clientes pueden decir que el pago fue rechazado. El listado lo lee en la misma consulta, sin una búsqueda por entrada.

El detalle y los resúmenes de eventos devuelven `currentAttendees` (confirmados), `heldAttendees` (retenidos mientras esperan pago o confirmación de asistencia) y `availableSpots` (`maxAttendees` menos ambos, `null` sin límite); un evento con `availableSpots` en 0 está completo aunque `currentAttendees` esté por debajo del límite.

Enlaces del evento al crear y actualizar (`POST /events`, `PATCH /events/{id}`, `POST /partner/events`, `PUT /partner/events/{id}` y los endpoints administrativos de eventos): `websiteUrl` y `paymentQrUrl` deben ser URLs `https`; si no, 400 `EVENT_URL_NOT_HTTPS`. `imageUrl` debe ser una portada gestionada (`/api/uploads/covers/<id>.webp`) o una URL `https` cuyo host sea el host público del almacenamiento (`app.storage.r2.public-base-url`) o uno listado en `app.events.image-hosts` (`EVENT_IMAGE_HOSTS`); si no, 400 `EVENT_URL_NOT_HTTPS` (no es `https`) o 400 `EVENT_IMAGE_HOST_NOT_ALLOWED`. Un valor igual al ya guardado se acepta tal cual, así los eventos guardados antes de estas reglas conservan sus enlaces; las lecturas nunca los reescriben.

## Pagos — Mercado Pago

Los controllers existen solo cuando `app.payments.enabled` es true; todos salvo
la conexión de cuenta exigen además `app.payments.settlement-enabled`, y el
checkout también `app.payments.checkout-enabled`. Las respuestas usan
`Cache-Control: no-store`.

| Método | Path | Acceso | Propósito |
|---|---|---|---|
| `POST` | `/events/{eventId}/registrations/{registrationId}/checkout` | Usuario | Body opcional `{returnToApp}`; devuelve `{attemptId, checkoutUrl}`, 202 mientras la URL no está lista |
| `GET` | `/payments/events/{eventId}/registrations` | `PARTNER` o `ADMIN` | Estado de pago/reembolso de 1–50 `registrationIds` de un evento propio (ADMIN: cualquier evento) |
| `GET` | `/payments/mercadopago/account` | `PARTNER` o `ADMIN` | `{connected, environment, commissionBasisPoints, commissionPercent}` |
| `POST` | `/payments/mercadopago/account/connect` | `PARTNER` o `ADMIN` | Body opcional `{returnToApp}`; devuelve `{authorizationUrl}` |
| `POST` | `/payments/mercadopago/account/complete` | `PARTNER` o `ADMIN` | Intercambia `state`/`code` para el organizador autenticado; 204 |
| `POST` | `/payments/mercadopago/connection/callback` | Público | Completa OAuth desde el `state` de un solo uso; devuelve `{returnToApp}` |
| `GET` | `/payments/receipt?token=` | Público | Solo el estado del comprobante, sin importes ni identidades |
| `POST` | `/payments/checkouts/{attemptId}/refund` | `PARTNER` o `ADMIN` | Solicita un reembolso, o vuelve a pedir uno que Mercado Pago rechazó; 202 |
| `POST` | `/payments/mercadopago/webhooks/{attemptId}` | Público, firmado | Despierta la conciliación de ese intento; firma inválida devuelve 401 |
| `POST` | `/payments/mercadopago/webhooks` | Público, firmado | Notificación de aplicación para un pago ya conocido |

## Enlaces compartidos — `/share`

`GET`/`HEAD` `/share`, `/share/en`, `/share/{path}/{id}` y
`/share/{path}/{id}/en` son públicos y devuelven vistas previas HTML `no-store`.
`path` es `wines`, `events` o `wine-routes`; el contenido inexistente devuelve 404.

## Rutas del vino — `/wine-routes`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/wine-routes?search=&country=&region=&difficulty=&page=&size=` | Usuario | Busca rutas publicadas; todos los filtros son opcionales y se combinan. `search` busca parte del nombre sin distinguir mayúsculas, `country` y `region` son exactos y `difficulty` es `SHORT`, `MEDIUM` o `LONG` (cualquier otro valor responde 400 `INVALID_REQUEST`) |
| `GET` | `/wine-routes/{id}` | Usuario | Detalle y paradas ordenadas |
| `GET` | `/wine-routes/hierarchy` | Usuario | Jerarquía país/región/subregión |
| `GET` | `/wine-routes/countries` | Usuario | Países presentes |
| `GET` | `/wine-routes/countries/{country}/regions` | Usuario | Regiones presentes |
| `GET` | `/wine-routes/countries/{country}/regions/{region}/subregions` | Usuario | Subregiones presentes |
| `POST` | `/wine-routes` | `WINE_ROUTE_CREATE` | Crea borrador |
| `POST` | `/wine-routes/{routeId}/stops` | `WINE_ROUTE_UPDATE[_OWN]` | Agrega parada y persiste la ruta |

Las respuestas de rutas llaman `active` al estado guardado `PUBLISHED` (`draft`, `active`,
`archived`); las solicitudes aceptan `published` o `active`. Cada parada de una ruta
publicada necesita latitud y longitud: publicar, reemplazar sus paradas o agregar una
parada sin ellas responde 422 `ROUTE_STOP_COORDINATES_REQUIRED` (también en
`/admin/routes`). Al reemplazar las paradas de una ruta ya publicada, una parada sin
coordenadas reenviada sin cambios respecto de una guardada (mismo nombre, descripción,
tipo, dirección y duración, en cualquier posición) se conserva, así las rutas publicadas
antes de esta regla se siguen guardando; una parada nueva o cambiada sigue necesitándolas.

## IA — perfiles y comparaciones

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/wines/{id}/ai-profile?language=` | Usuario | Lee caché, nunca genera; 404 si no hay perfil o la persona no puede ver el vino |
| `GET` | `/wines/{id}/ai-profile/status?language=` | Usuario | Estado del bundle completo; 404 si la persona no puede ver el vino |
| `POST` | `/wines/{id}/ai-profile` | Usuario | Asegura bundle `es`/`en`; idempotente si está completo; 404 si la persona no puede ver el vino |
| `POST` | `/wines/{id}/ai-profile/generate` | `WINE_UPDATE` | Fuerza regeneración administrativa |
| `PATCH` | `/wines/{id}/ai-profile` | `WINE_UPDATE` | Corrección manual por idioma |
| `POST` | `/wines/compare` | Usuario | Compara vinos distintos y reutiliza caché bilingüe |

Cambiar idioma no debe provocar otra llamada paga: la generación normal persiste
todos los idiomas soportados en una única operación.

## Partner — `/partner/events`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/partner/events?search=&page=&size=` | `EVENT_CREATE` | Eventos propios en cualquier estado, del más nuevo al más viejo; el `search` opcional se recorta y busca en título, lugar, ciudad, región o país sin distinguir mayúsculas, y uno vacío lista todos los eventos propios |
| `POST` | `/partner/events` | `EVENT_CREATE` | Crea reutilizando dominio de eventos; los enlaces siguen las reglas de eventos (400 `EVENT_URL_NOT_HTTPS`, `EVENT_IMAGE_HOST_NOT_ALLOWED`) |
| `PUT` | `/partner/events/{id}` | `EVENT_UPDATE[_OWN]` | Actualiza evento propio; `clearFields` vacía campos opcionales; pedir `CANCELLED` responde 400 `USE_CANCEL_ENDPOINT` |
| `DELETE` | `/partner/events/{id}` | `EVENT_DELETE[_OWN]` | Cancela evento propio; mismo cuerpo opcional que `PATCH /events/{id}/cancel` |

## Administración — `/admin`

Los controllers de catálogo, submissions y moderación admiten `ADMIN` o
`MODERATOR`. `/admin/users/**`, `/admin/notifications/**`, `/admin/app-versions/**` y el borrado de vinos, bodegas, eventos y rutas
requieren `ADMIN`. Las publicaciones requieren además `REVIEW_DELETE`; el retiro
de contenido desde una denuncia exige también esa autoridad. Las reglas de
ownership y conflicto de interés siguen aplicándose dentro del caso de uso.

| Recurso | Operaciones |
|---|---|
| `/admin/stats` | `GET` dashboard agregado; `totalUsers`, `activeUsers` y `users` son `null` salvo que quien llama sea `ADMIN` |
| `/admin/catalog-images` | `POST` JPEG/PNG en dataUrl; retorna imageUrl; ADMIN o MODERATOR |
| `/admin/wines` | `GET` lista, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}`, `POST /{id}/toggle-featured`, `POST /{id}/toggle-active`. #568: `POST` y `PATCH` aceptan `grapeComposition: [{grape, percent}]` opcional (percent entero de 1 a 100 o null, total de hasta 100, sin uvas repetidas; cuando viene también fija `grapes`, de mayor a menor porcentaje; `[]` indica que el vino no tiene uvas y borra ambos) y `vineyardAltitudeMinMeters`/`vineyardAltitudeMaxMeters` (de 0 a 6000, mínimo no mayor que el máximo, los dos o ninguno; un solo valor es mínimo = máximo). 400 `INVALID_GRAPE_COMPOSITION` o `INVALID_VINEYARD_ALTITUDE`. En `PATCH`, `clearFields` puede nombrar `grapeComposition` (las uvas quedan) y los dos campos de altitud; enviar un solo extremo de la altitud conserva el otro guardado |
| `/admin/wineries` | `GET` lista, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `/admin/events` | `GET` lista, `GET /{id}`, `POST`, `PATCH /{id}` (pedir `CANCELLED` responde 400 `USE_CANCEL_ENDPOINT`), `DELETE /{id}` y `PATCH /{id}/cancel` (mismo cuerpo opcional de cancelación que `/events/{id}/cancel`), `PATCH /{id}/publish` |
| `/admin/routes` | `GET` lista, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}`, `POST /{routeId}/stops`, `PATCH /{id}/publish`, `PATCH /{id}/archive` |
| `/admin/users` | `GET` lista (cada usuario suma `points` y `badgeTier`), `GET /{id}`, `PATCH /{id}`, `DELETE /{id}`, `PUT /{id}/role`, `POST /{id}/assign-role`, `/ban`, `/unban` |
| `/admin/notifications/push` | `GET` proveedor, interruptores y cambios recientes, `PUT /types/{type}` `{enabled}`, `GET /metrics?days=1\|7\|30`, `GET /engagement?days=1\|7\|30` (push de engagement enviados, abiertos, con baja y retenidos por tipo; lo sirve `EngagementAdministrationController` del módulo `engagement`) |
| `/admin/notifications/announcements` | `GET` historial (cada envío con su audiencia, `countryId` incluido), `POST` envío (202; un `requestId` UUID opcional en el cuerpo lo vuelve idempotente, una repetición devuelve el primer envío; `audience.countryId` opcional), `POST /preview`, `POST /test`, `GET /reach?kind&email&push[&language&regionId&countryId&role]` |
| `/admin/app-versions` | `GET` la versión mínima de la app para `IOS` y `ANDROID` (siempre las dos, en ese orden: `platform`, `minimumVersion`, `updatedAt`, email en `updatedBy`, cada uno `null` hasta el primer valor) y los 20 `recentChanges` más recientes, del más nuevo al más viejo; `PUT /{platform}` `{minimumVersion}` fija `major.minor.patch` o lo borra con `null`, exige `X-Admin-Reauthentication` y devuelve el mismo cuerpo; una plataforma desconocida responde 400 `NOT_AN_APP_PLATFORM` y una versión inválida 400 `INVALID_APP_VERSION`; guardar el mismo valor no registra cambios |
| `/admin/reviews` | `GET` lista (el autor suma `badgeTier`), `GET /{id}`, `DELETE /{id}` |
| `/admin/community/reports` | `GET` cola (cada caso suma `authorUsername`, `reviewerUsername`, `targetLabel`, `relatedTargetId` y `relatedTargetLabel`, que pueden ser `null`; las denuncias de calidad de catálogo no tienen denunciante y nombran el otro vino en `relatedTargetId`), `GET /overview`, `PATCH /{id}`, `POST /{id}/remove-content` |
| `/admin/review-publications` | `GET` pendientes (cada elemento suma `authorUsername` y `wineName`, que pueden ser `null`), `POST /{type}/{id}` decisión con revisión esperada y, si es un rechazo, un `reasonCode` predefinido |
| `/admin/wine-submissions` | `GET` lista, `GET /{id}`, `GET /{id}/image`, `PATCH /{id}/decision` con `{decision, reasonCode, note?}` (`reason` se sigue leyendo como el texto libre anterior); un código desconocido o de otra decisión responde 400 `E1001` con campo `reasonCode`; las etiquetas es/en de los motivos enviadas como `reason` se leen como su código; el detalle suma `decisionReasonCode` nullable, y un motivo predefinido guardado sin texto completa `reviewReason` en el idioma de `Accept-Language` (es por defecto) ([Vinos propuestos](../../modules/wines/submissions.md#decisiones-administrativas)) |
| `/admin/wine-catalog-suggestions` | #563. `GET ?page=0&size=20` (tamaño hasta 100, si no 422 `INVALID_PAGINATION`) sugerencias de catálogo de la IA pendientes, de la más antigua a la más nueva, como página de `{id, wineId, wineName, wineryName, field: GRAPES\|REGION\|COUNTRY\|ALTITUDE, proposedValue, proposedValues[], proposedComposition: [{grape, percent\|null}]\|null, proposedAltitude: {minMeters, maxMeters}\|null, sources: [{url, title\|null}], confidence: HIGH\|MEDIUM, status, catalogMatch: {id, name}\|null, createdAt, reviewedAt}`; `catalogMatch` es la única región o país del catálogo que coincide con el nombre propuesto (siempre null para uvas y altitudes). #568: cada sugerencia trae al menos una fuente verificada; `HIGH` indica fuentes en dos o más sitios y `MEDIUM` en uno; aprobar `GRAPES` escribe los porcentajes y las uvas, y aprobar `ALTITUDE` el rango de viñedos del vino. `POST /{id}/approve` con cuerpo opcional `{catalogId}` aplica el valor al vino y responde la sugerencia `APPROVED`; `POST /{id}/reject` la responde `REJECTED`. 404 sugerencia desconocida; 422 `CATALOG_SUGGESTION_ALREADY_REVIEWED`, `CATALOG_SUGGESTION_OUTDATED` (el vino ya tiene ese campo) o `CATALOG_SUGGESTION_UNRESOLVED` (sin una única coincidencia en el catálogo: enviar `catalogId`); 400 `INVALID_CATALOG_SUGGESTION_CHOICE` (`catalogId` desconocido, una región de otro país que el del vino, o `catalogId` en uvas o en una altitud) ([arquitectura de IA](../../modules/ai/architecture.md#sugerencias-de-catálogo-para-datos-faltantes)) |
| `/admin/social-posts` | Solo `ADMIN` (#489, #492, #497, #510). `GET ?status=&from=&to=&page=0&size=20` cola de publicaciones sociales ordenada por `scheduledFor` (todos los filtros opcionales), `GET /{id}`, `POST /plan` planifica los próximos 14 días y responde `{created, from, to}`, `POST /{id}/approve`, `POST /{id}/reject` `{reason, detail}` opcional (#556: `reason` es uno de `FACT_ERROR`, `CONFUSING`, `OFF_TONE`, `REPETITIVE`, `WEAK_VISUALS`, `WRONG_TIMING`, `OTHER`; `detail` solo con `OTHER`, opcional, hasta 500 caracteres y nunca solo espacios; un `reason` que no es un código se guarda como `OTHER` con ese texto como `detail`, cortado en un límite de palabra para entrar en 500 caracteres, así los clientes anteriores siguen funcionando; si no, 400 `INVALID_REJECT_REASON`), `PUT /{id}` reemplaza el texto de un idioma `{language: es\|en, hook, slides: [SLIDE], caption, hashtags, altText, cta}` (400 `INVALID_POST_COPY` si rompe un límite o el diseño de una placa es inválido; una placa `VERSUS` sin `spot` y `versusSpot` lo responde con `details: [{field: "slides[i]", reason: "SLIDE_VERSUS_SPOTS", message}]`, controlado solo al escribir, así las publicaciones guardadas o generadas sin ellos se siguen cargando; 400 `INVALID_POST_LANGUAGE` sin idioma válido), `POST /{id}/regenerate`, `POST /{id}/illustration` pide una nueva ilustración (202), `PUT /{id}/schedule` `{scheduledFor}` mueve una publicación que no empezó a publicarse a un instante ISO-8601 futuro (200 con la publicación; 400 sin un instante válido, 400 `SOCIAL_POST_SCHEDULE_NOT_FUTURE`, 409 `SOCIAL_POST_DATE_TAKEN` si otra publicación sale esa fecha de Argentina, 409 `INVALID_POST_TRANSITION` para una publicación `SCHEDULED`, `PUBLISHED` o `FAILED`), `POST /{id}/publish-now` empieza a publicar una publicación `APPROVED` en todas las redes habilitadas a la vez, sin respetar los horarios mínimos de las redes (202 con la publicación `SCHEDULED`; 409 `SOCIAL_PUBLISHING_OFF`, `INVALID_POST_TRANSITION` o `SOCIAL_POST_MEDIA_NOT_READY`), `POST /{id}/publications/{network}/retry` vuelve a publicar en una red fallida (`network` sin distinguir mayúsculas: `instagram`, `facebook`, `threads`, `tiktok`; 202 con la publicación; 409 `INVALID_PUBLICATION_TRANSITION` si esa red no está `FAILED`, 409 `INVALID_POST_TRANSITION` si las placas no están listas, 409 `SOCIAL_PUBLISHING_OFF` con la publicación o la red apagadas, 400 `INVALID_REQUEST` con una red desconocida, 404 sin publicación en esa red); una acción que no corresponde al estado responde 409 `INVALID_POST_TRANSITION` (también editar, regenerar, rechazar o pedir ilustración en una `SCHEDULED` o `PUBLISHED`). `GET /wine-days?year=` calendario del año con `date` resuelta. `GET /pillars` pilares en orden de rotación `{code, nameEs, nameEn, weight, active, autoApprove, performance: {measuredPosts, views, interactions, factor}, autoApproveGloballyEnabled}` (`factor` 1.0 es neutro; `autoApproveGloballyEnabled`, #556, indica si el trabajo de aprobación automática corre, `MARKETING_AUTO_APPROVE_ENABLED` con marketing encendido: mientras es false el `autoApprove` de un pilar no aprueba nada); `PUT /pillars/{code}/auto-approve` y `PUT /pillars/{code}/active` con `{enabled: boolean}` responden 200 con el pilar, 400 sin `enabled`, 404 con un código desconocido y, al apagar el último pilar rotativo activo, 409 `LAST_ROTATING_PILLAR`. Cada publicación: `{id, status, scheduledFor, pillar, wineDay, copies: {es, en}, generation, review, media, publishing, publications, createdAt, updatedAt}`; cada texto es `{hook, slides: [SLIDE], caption, hashtags, altText, cta, illustration}` y SLIDE (#556) es `{title, body, layout: SPOT\|CHART\|VERSUS\|null, spot, versusSpot, chart: {kind: DOTS\|BARS\|SCALE, from, to, rows: [{label, value, versus}]}\|null}`: `title` es el titular (≤ 40) y `body` la tira de texto (≤ 160); una placa sin `layout` no tiene diseño (guardada antes de #556) y los demás campos de diseño son null; `spot` (cualquier layout) y `versusSpot` (solo `VERSUS`) son códigos del catálogo cerrado de spots (`soil-limestone`, `soil-clay`, `soil-granite`, `soil-slate`, `sun-climate`, `relief-altitude`, `rain`, `barrel`, `steel-tank`, `map-vineyard`, `vine-spring`, `vine-summer`, `vine-autumn`, `vine-winter`, `thermometer`, `grape-malbec`, `grape-cabernet-sauvignon`, `grape-merlot`, `grape-syrah`, `grape-tempranillo`, `grape-pinot-noir`, `grape-chardonnay`, `grape-sauvignon-blanc`, `grape-torrontes`, `glass-white`, `glass-rose`, `glass-red`, `glass-orange`, `aroma-red-fruit`, `aroma-black-fruit`, `aroma-citrus`, `aroma-floral`, `aroma-spice`, `aroma-wood`, `food-cheese`, `food-red-meat`, `food-poultry`, `food-fish`, `food-vegetables`, `food-dessert`); `chart` es obligatorio en `CHART` (filas sin `versus`), opcional en `VERSUS` (`DOTS` o `BARS`, cada fila con `versus`) y no va en `SPOT`, con 1 a 5 filas, etiquetas y extremos de escala ≤ 24, valores de 1 a 5 y `from`/`to` obligatorios en `SCALE`; en el `PUT` el layout y el tipo de gráfico no distinguen mayúsculas y un layout, spot o tipo de gráfico desconocido es 400 `INVALID_POST_COPY`; `review` suma `automatic` (aprobada por su pilar, sin revisor, `reason = AUTO_APPROVED`), `reviewedByName` y `editedByName`, que admiten null (los nombres de usuario de quien revisó y de quien editó, junto a `reviewedByEmail` y `editedByEmail`), y `reasonDetail` (#556: el `reason` de un rechazo es su código y `reasonDetail` el detalle de `OTHER`, si no null; un rechazo guardado antes de #556 responde `OTHER` con el texto que se escribió como `reasonDetail`); `media` es `{status: PENDING\|READY\|FAILED, source: AI\|FALLBACK, error, illustrationReason, heroUrl, slides: {es, en}, updatedAt}` con `{instagram[], tiktok[], renderedFor}` por idioma, o `null`; `publishing` es `{startedAt, finishedAt, error}` o `null` hasta empezar; `publications[]` es `{network, status: QUEUED\|PUBLISHING\|PUBLISHED\|DRAFT_SENT\|FAILED, externalId, permalink, attempts, error, publishedAt, metrics}` con `metrics` `{views, reach, likes, comments, saves, shares, follows}` (un valor nulo es una métrica que la red no da) o `null` antes de la primera lectura |
| `/admin/social-accounts` | Solo `ADMIN` (#510). `GET` una fila por red, siempre las cuatro: `{network, mode: CONFIG\|OAUTH, configured, connected, accountId, displayName, status: CONNECTED\|REFRESH_FAILED\|null, expiresAt, lastError}`, nunca un token; `GET /{network}/connect` devuelve `{authorizeUrl}` para Threads o TikTok (422 `SOCIAL_ACCOUNT_NOT_OAUTH` para Instagram y Facebook, 422 `SOCIAL_ACCOUNT_NOT_CONFIGURED` sin la app de la red, 422 `SOCIAL_ACCOUNT_ENCRYPTION_KEY_MISSING` sin clave de cifrado); `DELETE /{network}` borra la cuenta conectada (204; 404 si no había; 409 `SOCIAL_ACCOUNT_CONFIGURED_BY_SECRETS` para Instagram y Facebook); una red desconocida responde 404 |

La vuelta de OAuth del agente de redes es pública: `GET /public/social-accounts/{network}/callback?code=&state=&error=`
(#510) consume el `state` de un solo uso y siempre responde 302 a `<frontend>/admin/social-posts?account=<red>&result=connected|error`
(o `?result=error` con una red desconocida), con `Cache-Control: no-store` y `Referrer-Policy: no-referrer`, sin código,
`state` ni token. Es la URI de redirección que se registra en Threads y TikTok
([configuración de las redes](../../infra/guides/social-networks-setup.md)).

La decisión de submission acepta aprobar como vino nuevo, fusionar con uno
existente, rechazar o solicitar correcciones. Registra revisor, motivo y fecha.

Operaciones solo de API: la web y la app no llaman a `PATCH /admin/events/{id}/publish`,
`PATCH /admin/events/{id}/cancel`, `POST /admin/routes/{routeId}/stops`,
`PATCH /admin/routes/{id}/publish` ni `PATCH /admin/routes/{id}/archive`. Los dos clientes publican
y archivan con `PATCH /{id}` y el nuevo `status`, cancelan eventos con `DELETE /{id}`
y editan las paradas enviando la lista completa en `PATCH /admin/routes/{id}`. Estos endpoints quedan
para Swagger y scripts, con la misma autorización y las mismas reglas de dominio
([administración](../../modules/admin/architecture.md)).

### Orden de las listas del panel

Las listas paginadas del panel aceptan dos parámetros opcionales (#556): `sortBy`, una de las claves de columna
de abajo, y `sortDirection`, `asc` (por defecto) o `desc`; los dos ignoran mayúsculas. El orden abarca todo el
resultado antes de que `page` y `size` lo corten, y los empates terminan en el ID de la fila, así las páginas
no repiten ni saltean filas. Los campos marcados "vacíos al final" dejan las filas sin valor al final en las dos
direcciones, y un texto vacío o solo con espacios cuenta como sin valor; las columnas de estado y tipo ordenan por su código. Sin `sortBy` cada lista conserva su orden
anterior y `sortDirection` se ignora, valga lo que valga. Una clave desconocida, o una dirección desconocida
enviada con un `sortBy`, responde 400 `E1001` con `details[0].field` = `sortBy` o
`sortDirection` y `details[0].message` con los valores aceptados.

| Lista | Orden por defecto | Claves de `sortBy` |
|---|---|---|
| `GET /admin/wines` | nombre | `name`, `wineType` (después nombre), `ratingAverage`, `isActive` (ascendente: primero los inactivos, después nombre) |
| `GET /admin/wineries` | nombre | `name`, `establishedYear` (vacíos al final) |
| `GET /admin/events` | inicio más próximo, después más nuevo | `title`, `type`, `status`, `startDate`, `locationCity` (vacíos al final), `currentAttendees` |
| `GET /admin/routes` | más nueva | `name`, `status`, `estimatedDuration` (la columna Duración: categoría Corta, Media, Larga y después minutos; las rutas sin categoría al final) |
| `GET /admin/users` | usuario | `username`, `email`, `status` (bloqueo y después activo; ascendente: deshabilitado, activo, bloqueado), `lastLoginAt` (los que nunca ingresaron al final) |
| `GET /admin/reviews` | más nueva | `rating`, `title` (vacíos al final), `likesCount`, `createdAt` |
| `GET /admin/wine-submissions` | más nueva | `wineName`, `wineryName`, `status`, `createdAt` |

Las columnas calculadas desde otros módulos (puntos y rol del usuario, autor y vino de la reseña, cantidad de
vinos de la bodega, paradas de la ruta, autor de la propuesta) y las compuestas (país/región, días/km, rango de
precio, bodega del vino) no se ordenan. El historial de anuncios y las tablas de métricas y engagement de push no
están paginados, así que la web las ordena en el navegador. Con texto o un filtro, el orden de vinos se aplica a
los vinos que coinciden; la lista de vinos del panel sin filtros combina vinos activos e inactivos leídos por
índices parciales (ver [rendimiento de consultas](../data/query-performance.md)).

## Términos y aceptación — `/legal`

`GET /legal/terms/current` y `GET /legal/terms/versions/{version}` son públicos
y reciben `locale=es|en`. `GET /legal/acceptance` y `POST /legal/acceptance`
requieren sesión. La selección contiene versión, idioma, huella y aceptación
afirmativa. `POST /auth/register` admite el mismo objeto en `termsAcceptance`.
En los dos, un idioma distinto de `es` o `en` responde 422 `LEGAL_LOCALE_INVALID` y
no guarda nada.
No se recibe un usuario destino; se usa el principal autenticado.

Contratos completos y despliegue gradual:
[aceptación contractual](../../modules/legal/architecture.md).


## Política de actualización de la app — `/app-versions`

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/app-versions/minimum` | Público | `{ios, android}`: la versión mínima admitida de la app móvil por plataforma, o `null` cuando no se bloquea ninguna versión |

La app móvil la consulta al abrirse y al volver al primer plano, sin sesión. Los
términos pendientes no la bloquean. El valor se lee de la base en cada pedido, así
que un cambio hecho en `/admin/app-versions` aplica sin desplegar.
## Referencias, archivos y salud

| Método | Ruta | Acceso | Propósito |
|---|---|---|---|
| `GET` | `/reference/wine-types` | Usuario | Tipos activos de vino |
| `GET` | `/reference/event-types` | Usuario | Tipos de evento |
| `GET` | `/reference/event-statuses` | Usuario | Estados de evento |
| `GET` | `/grape-types` | Usuario | Cepas activas |
| `GET` | `/regions/countries` | Usuario | Países |
| `GET` | `/regions` | Usuario | Regiones; cada una suma `averageAltitudeMeters` nullable (#563) y el rango de altitud de viñedos `altitudeMinMeters`, `altitudeMaxMeters`, `altitudeTypicalMeters` (#567, nullable hasta que una carga revisada los complete) |
| `GET` | `/regions/country/{countryId}` | Usuario | Regiones del país |
| `GET` | `/uploads/avatars/{filename}` | Público, validado | Sirve avatar público desde almacenamiento privado |
| `GET` | `/uploads/wine-labels/{filename}` | Público, validado | Sirve etiqueta publicada |
| `POST` | `/uploads/covers` | Permiso de crear/editar evento o ruta según `kind` | Multipart `kind=EVENT\|WINE_ROUTE` y `file`; retorna ID, URL y dimensiones WebP |
| `GET` | `/uploads/covers/{id}.webp` | Visibilidad del recurso/propietario/staff | Portada administrada; `no-store`; borradores privados dan 404 sin acceso, igual que un nombre que no es el ID de una portada |
| `GET` | `/uploads/social/{key}` | Público, validado | Placa o ilustración de una publicación social con almacenamiento local o S3 (#492); `image/jpeg` o `image/png`, caché pública inmutable de un año; clave inválida o ausente da 404. Con R2 las sirve el Worker de `images.vinnot.com` |
| `GET` | `/health` | Público | Health de aplicación |
| `GET` | `/version` | Público | Nombre/versión/timestamp |
| `GET` | `/actuator/health` | Público | Health operativo Spring |

Las imágenes en cuarentena no se sirven por `/uploads`; sólo por el endpoint
admin protegido y con headers de no-cache. Los avatares y etiquetas nuevos en R2
usan URLs de `images.vinnot.com`; el Worker no expone cuarentena ni portadas.
Una portada con Bearer vencido devuelve 401 para renovar sesión; sin credenciales
se evalúa su visibilidad pública. [Contrato de imágenes](../use-cases/uploads-and-reference-data.md).

## Respuesta de error

El body de `GlobalExceptionHandler.ErrorResponse` contiene `timestamp`, `path`, `status`, `code`, `message` y `details`. Bean Validation agrega detalles por campo; un campo JSON o un parámetro con un valor de tipo incorrecto (como un nombre de enum desconocido) responde 400 `INVALID_REQUEST` con `details` que nombra el campo y los valores aceptados. Una `DomainException` que nombra qué rompió su regla también lo responde en `details` (`field`, `reason`, `message`; por ejemplo `SLIDE_VERSUS_SPOTS` bajo `INVALID_POST_COPY`); los demás errores de dominio dejan `details` en null. Las fechas que no se pueden leer responden 400 `INVALID_DATE`, las subidas por encima del límite multipart 413 `REQUEST_BODY_TOO_LARGE`, una violación de unicidad 409 `DUPLICATE_ENTRY` y cualquier otra violación de integridad 409 `DATA_INTEGRITY_VIOLATION`. `requestId` no es un campo de ese record: la correlación se devuelve en `X-Request-ID` y se utiliza en logs/MDC. Los filtros previos a MVC tienen sus propios writers. Los mapeos exactos se describen en [errores](errors-transactions-and-consistency.md).

## Mantenimiento del catálogo

Al cambiar un controller se debe actualizar:

1. OpenAPI y prueba MVC/seguridad;
2. cliente y DTO de web/mobile si consume la operación;
3. este catálogo en ambos idiomas;
4. caso de uso y modelo de datos afectados;
5. rate limit y permisos si cambia exposición o costo.
