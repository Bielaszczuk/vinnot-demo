# Estado remoto y transporte web

## Propietarios y composición

TanStack Query conserva respuestas y estados remotos. Redux conserva identidad
y preferencias. Los formularios y modales son estado de presentación.
`QueryProvider` instancia el QueryClient con staleTime de cinco minutos,
gcTime de treinta, un retry de queries y sin refetch automático por foco.
`shouldRetryQuery` omite ese retry ante errores de cliente que responden igual
en cada intento (`4xx` salvo `408` y `429`), así un id mal formado o
inexistente muestra su estado de no encontrado enseguida. Las mutations no
tienen retry global.

El grafo es page → ViewModel/hook → servicio → cliente DTO → Axios. Un mapper
normaliza la respuesta antes de que llegue a la vista. Este cliente usa servicios
de aplicación con dependencias concretas de infraestructura; no debe describirse
como un contenedor de inyección de puertos que no existe.

## Identidad de caché

`queryKeys.ts` centraliza claves jerárquicas:

| Familia | Argumentos significativos |
|---|---|
| wines | parámetros de búsqueda (bajo `searches()`); ID para detalle |
| reviews | vino, página y filtro; ID de reseña para comentarios |
| AI profile/status | ID del vino e idioma |
| compare | ID A, ID B e idioma; raíz independiente de wines |
| events | filtros o posición/radio (`allNearby()`, `allDiscovery()`); evento para inscripción propia y cobros del organizador |
| wineries / wineRoutes | filtros, ID, jerarquía geográfica |
| cellar / users | filtros de cava y estadísticas propias |
| admin / partner | recurso, filtros/página e ID de detalle |
| community | miembro, luego denuncias, bloqueos, moderación, publicaciones o resumen |
| tickets / payments | página o ID de entrada; token de comprobante; cuenta de cobro por miembro |
| device | ubicación del dispositivo; país de una posición |

Todos los hooks arman sus claves con `queryKeys.ts`; los predicados de
invalidación comparan contra la raíz de la familia (`queryKeys.events.all[0]`),
nunca contra un literal repetido. Las fábricas de publicaciones sociales y
cuentas sociales de admin extienden `queryKeys.admin.all`.

Las claves se construyen con los argumentos del hook, no con la URL HTTP.
Una clave distinta separa respuestas en memoria; no garantiza cancelar la
solicitud anterior ni conservar todos los filtros en la URL del navegador.

## Mutaciones e invalidación

Los hooks de cada módulo declaran `onSuccess` e invalidan familias o detalles.
Toda mutación de reseña o de cava (crear, editar y eliminar una reseña; agregar
rápido, editar y quitar una entrada de cava) llama a `invalidateTastingViews`
(`tastingCache.ts`), porque el backend mantiene sincronizadas la reseña y su
entrada de cava: marca como desactualizados el detalle del vino cuando se
conoce, la búsqueda y las listas de vinos, la cava, el perfil público propio
con sus reseñas y su cava, las estadísticas y los puntos propios, la moderación
pendiente y las vistas de reseñas de admin. Editar o quitar una entrada de cava
que otro dispositivo ya quitó (404) refresca las mismas vistas, así la tarjeta
desaparece, y avisa que el vino ya no estaba en la bodega. Los formularios de
cava validan los límites de la API antes de enviar (precio cero o mayor y menor a
100.000.000, notas de hasta 10.000 caracteres) y muestran los errores de campo
del servidor en su campo. Los módulos admin y partner tienen
namespaces propios.
El alcance exacto se consulta en los hooks de mutación, no se infiere por
similitud entre endpoints públicos y administrativos.

Crear/editar/eliminar un evento partner invalida listas partner, listas públicas,
cercanos, discovery, administración de eventos y estadísticas. Editar/eliminar
también invalida el detalle público de ese evento, incluidas sus inscripciones;
no afecta detalles de otros eventos ni catálogo de vinos. Sólo se ejecuta tras
éxito, nunca en `onError`. La mutación espera la actualización de las consultas
activas invalidadas antes de completar su callback de éxito.

```mermaid
sequenceDiagram
    participant V as ViewModel
    participant M as Mutation hook
    participant S as Service
    participant B as Backend
    participant Q as QueryClient
    V->>M: input
    M->>S: execute
    S->>B: request DTO
    alt success
        B-->>S: response
        S-->>M: mapped model
        M->>Q: invalidate declared keys
        Q-->>V: refreshed query result
    else failure
        B-->>M: normalized error
        M-->>V: mutation error
    end
```

[Ver diagrama de «Mutaciones e invalidación» completo](https://images.vinnot.com/docs/diagrams/v1/es/frontend-web-architecture-remote-state-and-transport-af293e1bd60d.svg)

## Transporte y sesión

`infrastructure/http/http.ts` configura base URL, timeout y Bearer.
Auth inyecta getter de access token, renovación y callback de expiración.
Un primer 401 elegible inicia refresh; los concurrentes esperan y se reintentan
con el token nuevo. `/auth/*` y requests ya reintentadas quedan excluidos.

La inicialización de sesión es una operación distinta al interceptor: el store
obtiene access mediante cookie en `/auth/web/refresh` y consulta `/auth/me`. Véase
[autenticación](../../modules/users/architecture.md).
Cada pedido a la API lleva `Accept-Language` con el idioma actual de la app
(`es-AR` → `es`, `en-US` → `en`), para que el backend pueda localizar textos
como las etiquetas de motivos. `I18nProvider` inyecta una función que lee el
idioma de i18n con `configureHttpLanguage` (`infrastructure/http/acceptLanguage.ts`),
así el encabezado sigue un cambio de idioma sin que el transporte importe i18n;
los clientes públicos sin sesión (callback de pago, comprobantes) salen de
`createPublicApiHttp` y también lo envían. Los métodos IA siguen enviando
`language`. Tras un cambio de idioma, `useLocalizedQueryRefresh` invalida las
consultas listadas en `languageDependentQueryKeys` (`queryKeys.ts`), hoy sólo las
solicitudes de vinos del panel, cuyas etiquetas de motivo localiza el backend; el
resto de la caché no depende del idioma y se conserva.

## Caché, red y recuperación

`keepPreviousData` permite conservar datos durante cambios de argumentos.
`isLoading`, `isFetching`, resultado anterior y resultado actual no expresan
lo mismo. Los consumidores seleccionan qué estado mostrar.
`enabled` controla consultas condicionadas, como un detalle sin ID.

Una comparación es una query desde la perspectiva de caché, aunque su transporte
es POST. Su hook desactiva retry automático y refetch por foco, reconexión o
remontaje; su raíz `compare` la aísla de invalidaciones del catálogo `wines`.
Una selección nueva/idioma sin entrada de caché inicia la solicitud. Ante un
fallo, la página conserva ambos vinos y nombra la causa: sin conexión, demora,
demasiadas solicitudes, servicio no disponible o un fallo genérico, cada una con
reintento explícito e indicador de carga; si un vino ya no existe, pide elegir
otro en lugar de reintentar. Las pantallas presentan el resultado; el backend decide reutilización
de IA, permisos y consistencia persistente.

AuthProvider limpia QueryClient al cambiar identidad o finalizar sesión.
La caché y el access son de memoria; localStorage no almacena tokens ni consultas.
Las mutaciones de cookies usan Web Locks entre pestañas y una cola por pestaña.
Si la política de privacidad deniega Web Locks con `SecurityError` antes de iniciar
la operación, se conserva únicamente la cola local. Una operación ya iniciada
nunca se repite mediante esta alternativa. Bloquear cookies impide restaurar la
sesión tras recargar; los tokens no se trasladan a otro almacenamiento para eludir esa decisión.

## Evidencia

- [Claves](../../../../frontend-react/src/presentation/hooks/queries/queryKeys.ts)
- [Transporte](../../../../frontend-react/src/infrastructure/http/http.ts)
- [Provider de sesión](../../../../frontend-react/src/app/providers/AuthProvider.tsx)
- [Comparación](../../../../frontend-react/src/presentation/hooks/queries/wine/useWineComparison.ts)
- [Diagramas HTTP](../diagrams/server-state-and-http.md)
