# Mapa funcional mobile

## Propósito y alcance

Este mapa permite navegar a los circuitos detallados. Cada documento distingue
actor, entrada, estado de presentación, operación de aplicación y autoridad
backend. La presencia de un servicio no implica que todas sus operaciones estén
expuestas en todas las pantallas.

## Circuitos

- [Información pública, políticas y soporte](../../modules/support/architecture.md)

| Área | Documento | Contenido |
|---|---|---|
| Identidad | [Autenticación y cuenta](../../modules/users/architecture.md) | Login, social, bootstrap, renovación, enlaces y perfil |
| Descubrimiento | [Catálogo y detalle](../../modules/wines/architecture.md) | Texto, filtros, paginación, navegación y consultas relacionadas |
| IA | [Perfiles y comparaciones](../../modules/ai/architecture.md) | Lectura/generación, idioma, selección y caché |
| Usuario | [Cava](../../modules/cellar/architecture.md#app) y [reseñas](../../modules/reviews/architecture.md#app) | Entrada personal, reseñas, likes y comentarios |
| Geografía | [Eventos](../../modules/events/architecture.md#app), [bodegas](../../modules/wineries/architecture.md#app) y [rutas](../../modules/wine-routes/architecture.md#app) | Descubrimiento, inscripción, pago con Mercado Pago, mapas y paradas |
| Gestión | [Administración y moderación](../../modules/admin/architecture.md#app) | Roles, catálogo y moderación |

## Escaneo: límite de plataforma

El reconocimiento de etiquetas es exclusivo de mobile.
El [caso de escaneo](../../modules/wines/architecture.md) cubre captura, OCR,
resultado, búsqueda manual, formulario con la misma imagen y envíos propios.
En "Mis vinos enviados" el motivo de la decisión de un moderador se lee de
`decisionReasonCode` y se muestra con las mismas etiquetas traducidas que eligió
el moderador (por ejemplo "La foto de la etiqueta no se lee bien"); "Otro" y las
decisiones anteriores sin código muestran el texto del moderador
(`reviewReason`), y una revisión automática conserva su `reasonCode` traducido.
Trazabilidad:
[submissionReason.ts](../../../../frontend-mobile/src/presentation/features/wine/submissionReason.ts),
[wines.service.ts](../../../../frontend-mobile/src/application/services/wines.service.ts).

## Lectura transversal

- [Estado remoto y transporte](../architecture/remote-state-and-transport.md)
- [Plataforma, idioma y persistencia](../architecture/platform-and-localization.md)
- [Secuencias y estados de producto](../diagrams/product-processes.md)
- [Estrategia de pruebas](../testing/strategy.md)

Carga, vacío, fallo, éxito y cancelación se documentan por operación. La matriz
de pruebas enumera criterios de verificación sin declarar cobertura inexistente.
Los defectos y propuestas de cambio se mantienen fuera del corpus canónico.

## Comunidad y moderación

Las reseñas y comentarios ofrecen denuncia contextual, denuncia del autor y bloqueo con confirmación. Los eventos/rutas ofrecen denuncia. Desde perfil se consultan casos propios y se desbloquean usuarios; el panel administrativo permite revisar y retirar reseñas/comentarios con motivo obligatorio. Ver el [contrato de comunidad](../../modules/community/architecture.md).

La hoja de denuncia no tiene botón Atrás; mientras se denuncia, Cancelar y Enviar quedan en un pie fijo, y al elegir «Otro» se muestra una ayuda que indica que hace falta una descripción breve. Repetir la denuncia del mismo contenido devuelve el mismo comprobante. Los usuarios bloqueados se desbloquean con un botón cuya etiqueta hablada nombra al usuario.

## Perfil público y puntos

- Un perfil público que responde 404 muestra el estado de no encontrado y descarta cualquier copia en caché; otros errores conservan el último perfil cargado. El perfil de una cuenta suspendida sigue visible.
- El perfil no incluye roles. Los rasgos del cuestionario de gusto son solo del dueño, así que otro visitante puede recibir `tasteTraits: null`.
- Los contadores del perfil, las métricas de comunidad y la barra de progreso de puntos leen a los lectores de pantalla una etiqueta y su valor juntos; una cantidad de cava oculta se lee como oculta. El selector de idioma informa el idioma elegido como marcado.
- Los porcentajes de familias aromáticas se redondean con el método del mayor resto, así los porcentajes enteros mostrados suman el total redondeado.
- El límite de la biografía (160) cuenta caracteres como puntos de código, así un emoji cuenta como un carácter en el contador y en el validador.
- Las sugerencias de seguimiento muestran cuántas reseñas escribió cada persona.
- La invitación al cuestionario de gusto espera a que carguen los puntos y a que se cierre cualquier celebración de puntos o bienvenida.
