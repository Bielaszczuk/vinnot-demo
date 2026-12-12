# Routing, acceso y estado web

## Matriz de acceso

| Nivel | Rutas | Guard |
|---|---|---|
| público sin shell | login, register, register/success, forgot-password, reset-password, verify-email, unsubscribe, confirm-email-change | ninguno |
| retorno de checkout | payments/return | ninguno; fuera de AppShell, estado por recibo opaco |
| onboarding | complete-profile | ProtectedRoute + TermsGate, fuera de AppShell |
| público | home, about, contact, help, legal y legal/:slug, legal/ranking, terms, privacy, cookies, content-policy | ninguno; la información legal no redirige por onboarding incompleto |
| estados de servicio | 403, 404, 500, 503, 429, offline, timeout, wildcard | ninguno; dentro de AppShell |
| catálogo | wines, detail, events, wineries, routes | AppShell + ProtectedLayout |
| autenticado | compare, scan, AI profile, profile, profile/points, taste-quiz, cellar, community, my-tickets, my-tickets/:id, users/:id, users/:id/followers, users/:id/following, feed | ProtectedLayout |
| partner | partner/events | PartnerLayout (`PARTNER` o `ADMIN`) |
| cuenta de cobro | partner/payments, partner/payments/callback | sin guard de ruta, fuera de AppShell; sólo existen con flag de pagos |
| administrativo | dashboard, wines, wines/:id/ai-profile, wineries, events, routes, reviews, wine-submissions, catalog-suggestions, publications, community | AdminLayout (`ADMIN` o `MODERATOR`) |
| admin estricto | users, notifications, social-posts, app-versions | AdminOnlyLayout (`ADMIN`) |

Todas las páginas salvo home y los estados de servicio (403, 404, 500, 503, 429,
offline, timeout) usan import lazy con `PageLoadingFallback`, incluidas las de
autenticación, entradas y retorno de checkout, así el bundle de entrada lleva
sólo el shell. El wildcard termina en NotFound dentro del shell.

## Providers y restauración

Auth se monta después de router/store/query para poder restaurar identidad,
configurar handlers de transporte, limpiar cache y navegar. La app se renderiza
mientras restaura la sesión: las páginas públicas se ven de inmediato, un guard
muestra un estado neutral sin redirigir prematuramente, y header, menú lateral y
home no muestran los controles de ingreso, registro o cuenta hasta que termina.

## Modelo de cache

```mermaid
flowchart LR
    URL["URL params/search"] --> VM["Page ViewModel"]
    VM --> Q["Query hook + key"]
    Q --> CACHE["TanStack Query cache"]
    CACHE --> SERVICE["Application service"]
    SERVICE --> CLIENT["API client"]
    CLIENT --> HTTP["HTTP transport"]
    MUT["Mutation"] --> INVALIDATE["targeted invalidation"]
    INVALIDATE --> CACHE
```

[Ver diagrama de «Modelo de cache» completo](https://images.vinnot.com/docs/diagrams/v1/es/frontend-web-architecture-navigation-and-state-8e3ca861e35c.svg)

La key incluye todos los parámetros capaces de cambiar el resultado. `enabled`
evita requests con IDs inválidos. `keepPreviousData` puede conservar una página
durante paginación sin presentar esos datos como respuesta de los filtros nuevos.

Seguir y dejar de seguir (`useFollowUser`) es optimista: el botón, el contador de
seguidores del perfil y cada lista cacheada bajo `social` cambian al instante; si
el request falla se restaura la copia previa y se avisa. Al terminar se invalidan
perfiles, listas y feed, pero no «Personas para seguir», para que la persona recién
seguida siga mostrando «Siguiendo» hasta que la lista se vuelva a cargar. La cava
de otra persona sólo se pide cuando el perfil dice `cellarVisible`; un `403
CELLAR_NOT_VISIBLE` se traduce en el servicio a un estado de cava bloqueada.

## Refresh y cierre

El interceptor no importa Redux. Auth registra funciones para leer access token,
renovar y manejar fallo. Un mutex/promesa compartida evita varios refresh. Logout
invalida la sesión backend cuando es posible y siempre limpia tokens/cache local. Cerrar
sesión desde el menú del encabezado o desde el menú lateral móvil usa el mismo
`useAuth().logout` y luego va a `/login`. Un cierre que la persona elige en otro lugar
(«Ahora no · cerrar sesión» del aviso de términos, desactivación y eliminación de la
cuenta) guarda la página donde ocurrió: en esa página `ProtectedRoute` la lleva al
inicio público en lugar de `/login?returnUrl=…`, y el registro se olvida cuando pasa
a otra página. Desactivar y eliminar también cierran la sesión del navegador en el
servidor, así la cookie de renovación de la cuenta cerrada no se rechaza en el
próximo inicio y el ingreso nunca muestra «Tu sesión expiró» después de un cierre que
la persona eligió. Confirman con un mensaje; cerrar la confirmación de identidad que
pide una acción sensible no es un error, no muestra ninguno y devuelve el foco al
botón que la inició.

## Roles y ownership

Los guards filtran experiencia, pero una respuesta `403` sigue siendo normal.
Partner puede editar sólo eventos propios; ese ownership no puede deducirse del
objeto mostrado. Cada ruta administrativa declara las authorities exigidas por
su endpoint backend.

## URL como contrato

El catálogo guarda `q`, `type`, `grape`, `country`, `region` y `page` en la URL
(`useUrlFilters`), así Atrás, recargar y los links compartidos restauran los mismos
resultados; una página mal formada es la primera. `country=` vacío significa
«todos los países» y apaga el país ubicado; paginar o buscar fija en la URL el país
ubicado. Un país enlazado en inglés o por código ISO (`?country=Bhutan`) filtra por
el nombre guardado en el catálogo, y el catálogo espera la lista de países antes
de su primer pedido, así nunca pide el nombre sin resolver. El texto de búsqueda
se corta en 512 caracteres, el límite de la API, con un aviso visible. Las
opciones de país, región y uva se rotulan en el idioma de la interfaz y se ordenan
por ese rótulo con `Intl.Collator` (`sortByLabel`), así «Bélgica» va antes que
«Bután» y «Germany» después de «France»; los filtros de eventos y rutas siguen la
misma regla. El selector de vinos de la comparación consulta el catálogo sólo mientras
está abierto y cuando se asentaron dos caracteres, así abrirlo nunca pide la lista sin
filtrar. El corte se muestra como «Corte»/«Blend» y la uva genérica como
«Otra»/«Other». La navegación marca como actual sólo la sección más específica
(`aria-current`), así `/wines/scan` resalta Escanear. Ver [catálogo](../../modules/wines/architecture.md).
Las listas paginadas del panel guardan su orden por columna como `sortBy` y
`sortDirection` (`useUrlSort`): sólo se leen las claves que acepta cada lista y
cambiar el orden vuelve a la primera página. Los buscadores de eventos y rutas guardan su propio texto y escriben
`?search=` 350 ms después de la última tecla (`useUrlSearchInput`); como el router aplica los cambios de URL en una
transición, sólo un cambio de URL que no sea la última escritura del buscador (Atrás, un link compartido, limpiar
filtros) reemplaza el texto tipeado. Modales y drafts no enviados permanecen locales.

## Estados obligatorios

Cada page trata carga, vacío, error recuperable, forbidden, not-found y éxito.
Una request cancelada por navegación no dispara toast. Errores de validación se
asocian a campos: 400 `INVALID_REQUEST` y 422 traen `details: [{ field, message }]`,
que se muestran en el campo cuando el formulario lo tiene. Conflicto muestra
decisión requerida; offline/timeout ofrecen retry seguro. `apiErrorMessage`
traduce códigos y estados, incluidos `INVALID_DATE`, `DATA_INTEGRITY_VIOLATION` y
413 `REQUEST_BODY_TOO_LARGE`.

## Casos de prueba

Se prueban redirect anónimo, retorno post-login seguro, roles, sesión restaurada,
refresh concurrente, limpieza por logout, navegación back/forward con filtros,
lazy fallback, 403/404 y ausencia de request con params inválidos.

## Scroll y retorno de acceso

`RouteScroll` coordina el viewport en el límite del router. PUSH a otra página
comienza arriba; un hash espera hasta dos segundos a su sección lazy y usa
`scroll-margin-top` para despejar la cabecera. Cambiar sólo querystring no
reinicia scroll. POP restaura la posición en memoria por key del historial;
observa altura durante hasta dos segundos, y la interacción del usuario cancela
una restauración tardía. Desmontar retira observers/listeners/timers y restaura
la política de scroll del navegador.

`ProtectedRoute` conserva pathname + query + hash en `returnUrl`, sin montar
contenido protegido durante la inicialización. `useAuthReturnPath` valida el
retorno interno y evita volver a rutas de autenticación. Login, registro,
confirmación de registro y completar perfil conservan esa intención en URL;
perfil completo retorna al destino, con los gates de términos vigentes, y
`/complete-profile` manda directo ahí a una cuenta que ya completó el
onboarding. El correo registrado llega a `register/success` en el estado de
navegación, nunca en la URL; un link viejo con `?email=` se pasa al estado y, sin
dirección, la página la pide antes de reenviar. Un enlace de verificación
inválido o usado ofrece pedir uno nuevo e iniciar sesión. Ingreso y registro
ignoran envíos repetidos mientras uno está en curso, y registrarse sin aceptar
los términos lo avisa y enfoca la casilla. Cambiar la contraseña termina todas
las sesiones (`sessionVersion` del backend), así que la web cierra sesión y abre
`/login`; la contraseña nueva cumple la política de registro antes de enviarse.

## Arranque anónimo y verificación de términos

`AuthProvider` inicia `initSession` sin bloquear la página. Sin access token, la aplicación usa
`authService.restoreSession`: 204 del adapter web significa sesión ausente,
no error de validación ni sesión vencida; no consulta `/auth/me` en ese caso.
Un arranque concurrente de la misma generación comparte restauración y perfil.
Logout/login cambian generación y descartan respuestas tardías. La renovación
para una operación protegida sigue siendo estricta: ausencia no equivale a
credenciales válidas. La cookie HttpOnly, Origin, header CSRF y rotación se
conservan; no se usa un indicador local como prueba de sesión o aceptación.

`TermsGate` bloquea contenido con un estado neutral mientras espera el estado
del servidor. Sólo muestra texto/checkbox/botones de consentimiento después de
confirmar que es necesario. Si el acuerdo ya está aceptado, pasa directamente
al contenido; un error conserva bloqueo y recuperación, y legales/contacto
siguen exentos. Registro mantiene su revisión y consentimiento explícitos.
