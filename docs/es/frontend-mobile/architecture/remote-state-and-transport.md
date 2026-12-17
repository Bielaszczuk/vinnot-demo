# Estado remoto, operaciones y transporte mobile

## Composición y responsabilidad

`presentation/store/api.ts` declara `appApi` con `createApi` y
`fakeBaseQuery<ApiError>`. Su reducer y middleware se integran en Redux.
No hay un QueryClient de TanStack en esta aplicación.

El hook de cada feature construye un `QueryRequest` o `MutationRequest`.
La clave identifica una operación de aplicación; no es un endpoint HTTP.
`application/operations/queryHandlers.ts` y `mutationHandlers.ts` seleccionan
el servicio. El servicio transforma la entrada, llama al cliente y devuelve
modelos mapeados. Sólo el cliente conoce método, ruta y DTO.

## Contrato de consulta

| Campo/estado | Significado |
|---|---|
| `key` | Nombre declarado en `queryOperationKeys`, por ejemplo `wine.list` |
| `params` | Argumentos serializables de la operación: filtro, página, ID o idioma |
| `skipToken` | El hook no suscribe una consulta, por ejemplo sin ID de detalle |
| `data` | Último resultado disponible del hook |
| `currentData` | Resultado correspondiente al argumento actual |
| `isLoading` | Carga inicial sin resultado |
| `isFetching` | Solicitud en curso, incluida una recarga con datos previos |
| `refetch` | Repetición explícita de la consulta suscrita |

`useTypedQuery` acepta además un `pollingInterval`; el historial de anuncios de
admin lo usa solo mientras un envío sigue saliendo. `useTypedQuery` y
`useTypedQueryList` adaptan el resultado genérico al tipo
esperado por la feature. Los tipos del hook no son validación de payload en
runtime: la normalización se realiza en servicios y mappers.

`wine.list` respeta el contrato de búsqueda del backend: una búsqueda de texto
simple envía sólo `search` (más el tipo, la uva, el país o la región que la
persona eligió) y nunca un `sortBy` por defecto, añada, precio, puntaje ni
destacado, porque cualquiera de ellos saca al backend de su camino por
relevancia. La página conserva `totalExact`: cuando es false el conteo dice «Más
de N vinos…», sea cual sea N. Todos los campos de búsqueda se detienen en 512
caracteres, el máximo que acepta la API (`SEARCH_MAX_LENGTH`).

## Invalidación implementada

`queryTags` y `mutationTags` son políticas puras de aplicación. Usan la clave y
los parámetros de la operación; el adaptador RTK aplica invalidación únicamente
si la mutación termina sin error, incluidos resultados `null`/204. Un fallo o
cancelación no implica que los datos hayan cambiado, con una excepción: un 404 de
`social.follow`, `wine.review.toggleLike`, `cellar.update` o `cellar.remove`
significa que el perfil, la reseña o la entrada de bodega en pantalla ya no
existe, así que invalida los mismos tags que un éxito y se refrescan las listas
que todavía lo muestran.

| Recurso consultado | Alcance de tag |
|---|---|
| Listas de vinos / vinos de bodega | `Wines:LIST`; vinos de bodega también `Wineries` |
| Detalle del vino | `Wines:<id>` |
| Perfil y disponibilidad IA | `WineProfiles:<id>`, compartido entre idiomas |
| Reseñas y estado de reseña propia | `WineReviews:<id>` |
| Comentarios | `WineComments:<wineId>` |
| Envíos propios | `WineSubmissions` |
| Eventos públicos, cercanos y discovery | `Events:LIST` |
| Detalle e inscripciones de evento | `Events:<id>` |
| Administración | `Admin:<recurso>`: wines, wineries, events, routes, users, reviews, submissions, stats, countries o regions |
| Notificaciones de admin | `Admin:notifications.push`, `.metrics`, `.preview`, `.reach` y `.history`; un interruptor refresca `notifications.push` y una prueba o un envío solo `notifications.history` |
| Bodegas, rutas, cava, usuario, partner y referencias | Familias `Wineries`, `WineRoutes`, `Cellar`, `User`, `Partner`, `References` |
| Comunidad: comprobantes, bloqueos, resúmenes y colas | Familia `Community` |
| Social: perfil público, seguidores, siguiendo, feed, sugerencias, reseñas y cava de un perfil | Familia `Social`; la invalidan seguir/dejar de seguir, bloquear, reseñar, la cava y editar el perfil propio |
| Puntos e insignias del usuario actual (`user.points`) | Familia `Points`; la invalidan sus propias acciones (`user.points.*`) y las acciones que pueden otorgar o quitar puntos (reseñar, dar me gusta, comentar, escanear, agregar a la cava, inscribirse a un evento, cancelar la inscripción, confirmar asistencia o informar un pago, editar el perfil o el avatar; `pointsTags`) |
| Comparación | Sin tags de invalidación automática |

Crear/editar/eliminar eventos como partner actualiza Partner, eventos públicos,
el detalle afectado cuando hay ID y la gestión/estadística administrativa de eventos.
No invalida usuarios ni vinos. Leer un evento partner no invalida nada.
Las operaciones admin conservan la actualización pública correspondiente a su
recurso; no invalidan todo el panel. Las reseñas actualizan puntuaciones y
proyecciones de cava/usuario sin releer perfiles IA. Generar un perfil actualiza
ese perfil, su disponibilidad y catálogo, sin refrescar los perfiles de otros vinos.
Cuando una operación no aporta ID se utiliza el alcance de familia del recurso
afectado, no una invalidación de toda la aplicación.

RTK Query recarga entradas invalidadas con suscriptores; las no suscritas se
descartan para una lectura posterior. La política no reemplaza objetos de dominio
directamente. Escanear y comparar no invalidan el catálogo. La comparación tampoco
se repite al recuperar foco ni conexión: sus solicitudes responden a
selección/reintento del usuario.

Una consulta cuyo último intento falló no aporta tags, así las escrituras
posteriores no la vuelven a ejecutar (una búsqueda del catálogo que falla ya no se
repite después de cada reseña). Vuelve a ejecutarse con su acción de reintento, al
recuperar foco o conexión, con el gesto de actualizar o con argumentos nuevos. El
gesto de actualizar del detalle del vino también recarga las páginas de reseñas
de ese vino y el estado de la reseña propia (`useRefetchWineReviews`), incluidas
las que fallaron.

## Secuencia de lectura y escritura

```mermaid
sequenceDiagram
    participant UI as Screen / feature hook
    participant Q as appApi
    participant O as Application operations
    participant S as Application service
    participant C as HTTP client
    UI->>Q: key + params
    Q->>O: executeQueryOperation
    O->>S: invoke use-case-oriented method
    S->>C: DTO request
    C-->>S: raw response
    S-->>Q: mapped result
    Q-->>UI: query state
    UI->>Q: mutation key + params
    Q->>O: executeMutationOperation
    O-->>Q: result or normalized error
    alt success, including null result
        Q->>Q: invalidate affected resource tags
        Q-->>UI: subscribed queries update
    else failure or cancellation
        Q-->>UI: error, no invalidation
    end
```

[Ver diagrama de «Secuencia de lectura y escritura» completo](https://images.vinnot.com/docs/diagrams/v1/es/frontend-mobile-architecture-remote-state-and-transport-62231e761192.svg)

## Errores, reintento y cancelación

`toApiError` conserva `message`, `status`, `code` y `details` disponibles.
El transporte normaliza Axios; el escáner aplica además su clasificador de
errores para seleccionar mensajes. La recuperación concreta pertenece a cada
flujo, no a una promesa de retry uniforme. Una lectura de detalle respondida con
404 o 400 (un id mal formado como `/wines/abc`) muestra el estado de no encontrado
de la pantalla, sin reintento (`retryableLoadError`); el detalle de vino pide el
estado del perfil IA y de la reseña propia, y registra la vista, sólo después de
cargar el vino. Los likes de reseñas son idempotentes (`{liked, likesCount}`); un
like sobre una reseña borrada mientras tanto dice «Esta reseña ya no está
disponible.». Editar una entrada de bodega quitada desde otro dispositivo dice
«Este vino ya no está en tu bodega.» y cierra la hoja; quitarla de nuevo cuenta
como quitada.

Los detalles de validación (`details: [{field, message}]` de 400 `E1001` y 400
`INVALID_REQUEST`, o el mapa heredado) se vuelven errores por campo con
`serverFieldErrors`: cada campo nombrado muestra «Revisá este dato.» traducido y el
texto en inglés del servidor nunca llega a la UI. El servicio de auth lo usa en
registro e inicio de sesión, y `getMutationFieldErrors` en mutaciones como editar
perfil y cambiar contraseña. El registro además marca en su campo un email o
usuario ya usado (`EMAIL_ALREADY_EXISTS`, `USERNAME_ALREADY_EXISTS`) y vuelve a
mostrar el aviso de error de arriba. Tienen texto propio, entre otros,
`ACCOUNT_LOCKED`, `LEGAL_LOCALE_INVALID` (se recargan los términos),
`FIRST_NAME_REQUIRED`, `USERNAME_ALREADY_EXISTS` al editar el perfil, `E2001`
(contraseña actual incorrecta, marcada en ese campo) y `WEAK_PASSWORD` (marcada en
la nueva); los formularios de catálogo suman `DATA_INTEGRITY_VIOLATION`,
`INVALID_DATE` y `REQUEST_BODY_TOO_LARGE`, que las subidas de imagen también
muestran como «demasiado grande». Un refresh respondido con `ACCOUNT_DEACTIVATED`
termina la sesión guardada igual que `ACCOUNT_LOCKED`.

`useOperationMutation` expone cancelación de la promesa RTK. El dispatcher pasa
`AbortSignal` al handler y la operación de escaneo lo propaga al servicio/cliente.
El ViewModel del escáner también descarta captura/OCR/respuestas de intentos
abandonados. Cancelar el transporte no garantiza detener trabajo ya iniciado en
el servidor; véase [ciclo del escáner](../diagrams/scan-lifecycle.md).

## Identidad y ciclo de aplicación

Los thunks de login y autenticación social reinician `appApi` al establecer una
sesión. `clearSession` limpia persistencia y reinicia la caché; el reducer borra
la identidad al comenzar esa operación. `AuthProvider` inyecta callbacks de
tokens y refresh en Axios para evitar una dependencia de infraestructura al store.

`refetchOnFocus` y `refetchOnReconnect` están configurados en `appApi`. Los
listeners y el lifecycle nativo del store entregan los eventos de foco. La app no
tiene un monitor de red nativo, así que el transporte es la señal de reconexión:
un `NETWORK_ERROR` marca la API sin conexión y la siguiente solicitud exitosa la
marca conectada, lo que recarga una vez las consultas montadas. La configuración
no equivale a persistencia offline ni sincronización en segundo plano.

`GET /app-versions/minimum` usa la instancia compartida `http` sin requerir
sesión: un token vencido en esa ruta pública llega al backend como llamada
anónima, así no inicia un ciclo de renovación. Su cliente usa un tiempo de espera
más corto y `useAppUpdateRequirement` trata cualquier error como "sin mínima"
(ver [navegación y estado](./navigation-and-state.md)).

## Evidencia y lectura relacionada

- [API Redux](../../../../frontend-mobile/src/presentation/store/api.ts)
- [Claves y tags](../../../../frontend-mobile/src/application/operations/types.ts)
- [Handlers](../../../../frontend-mobile/src/application/operations/queryHandlers.ts)
- [Adaptador de mutaciones](../../../../frontend-mobile/src/presentation/store/mutationAdapter.ts)
- [Sesión y cuenta](../../modules/users/architecture.md)
