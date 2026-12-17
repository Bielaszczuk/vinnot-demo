# Vinos

El catálogo de vinos de Vinnot: buscarlo y filtrarlo, recorrer sus páginas y ver
la ficha de cada vino. En la app suma el escáner de etiquetas, que reconoce un
vino con la cámara, y el circuito para proponer los vinos que todavía no están
en el catálogo. El alta y la edición de vinos por el equipo están en
[Administración](../admin/README.md); el perfil con IA y las comparaciones, en
[Perfiles y comparaciones IA](../ai/README.md); las reseñas, en
[Reseñas](../reviews/README.md).

- Código del módulo: `WIN`.
- Backend: paquete [`wine`](../../../../backend/src/main/java/com/vinnot/wine/).
- [Casos de uso](use-cases/README.md) · [Requisitos](requirements.md) ·
  [Arquitectura](architecture.md) · [Vinos propuestos](submissions.md) ·
  [Pruebas](testing.md)

## Actores

| Actor | Qué hace en este módulo |
|---|---|
| Usuario autenticado | Busca, filtra y abre vinos; en la app escanea etiquetas y propone vinos |
| Servicio de ubicación | Sugiere el país del dispositivo como filtro inicial |
| Proveedor de reconocimiento | OpenAI lee la etiqueta cuando el texto del dispositivo no alcanza y elige entre las candidatas del escaneo |
| Proveedor de embeddings de imagen | Google Gemini convierte en vectores las imágenes de etiquetas del catálogo y la foto escaneada para la búsqueda visual |
| Investigador de catálogo | Google Gemini, con búsqueda en Google, busca las uvas, la región, el país o la altitud que le faltan a un vino; Vinnot guarda solo los valores que verifica en las páginas citadas, y esperan la revisión del equipo ([UC-ADM-16](../admin/use-cases/uc-adm-16-review-catalog-suggestions.md)) |
| Servicio de email | Avisa a quien propuso un vino cada cambio de estado |

## Reglas de negocio

| Regla | Detalle | Dónde |
|---|---|---|
| Acceso | El catálogo, el detalle, las uvas y los tipos de referencia requieren sesión | [`SecurityConfig.java`](../../../../backend/src/main/java/com/vinnot/shared/infrastructure/config/SecurityConfig.java) |
| Vinos visibles | El catálogo muestra solo vinos activos; el detalle de un vino inactivo solo lo ven el equipo de catálogo y quien lo creó | [`ResourceReader.java`](../../../../backend/src/main/java/com/vinnot/shared/domain/valueobject/ResourceReader.java) |
| Paginación | Páginas de hasta 20 y solo los primeros 500 resultados | [`PublicWineCatalogAccessPolicy.java`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/policy/PublicWineCatalogAccessPolicy.java) |
| Texto de búsqueda | Hasta 512 caracteres; prefijo y contenido, y similitud si no hay resultados; ignora tildes y mayúsculas («septima» encuentra «Séptima») | [`WineSearchNativeRepository.java`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/persistence/search/WineSearchNativeRepository.java) |
| Tipos de vino | `RED`, `WHITE`, `ROSE`, `SPARKLING`, `DESSERT`, `FORTIFIED` y `ORANGE` | [`WineType.java`](../../../../backend/src/main/java/com/vinnot/wine/domain/valueobject/WineType.java) |
| Foto de etiqueta | JPEG o PNG, hasta 8 MiB y 24 Mpx, con lados mínimos de 320 y 720 px y luz y foco suficientes | [`WineLabelUploadValidator.java`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/WineLabelUploadValidator.java) |
| Escaneo | Respuesta en 18 segundos como máximo; no guarda la foto; búsqueda por texto, búsqueda visual y elección entre candidatas con el modelo de visión | [`ScanWineLabelCommandHandler.java`](../../../../backend/src/main/java/com/vinnot/wine/application/command/handler/ScanWineLabelCommandHandler.java) |
| Códigos de barras | Un código confirmado (veredictos `CONFIRMED`) para un vino activo por al menos dos miembros, y por más miembros que cualquier otro vino, responde el escaneo como coincidencia exacta sin IA | [`JdbcWineBarcodeConfirmations.java`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/persistence/adapter/JdbcWineBarcodeConfirmations.java) |
| Veredicto del escaneo | Un veredicto por escaneo (`CONFIRMED`, `CORRECTED`, `NOT_IN_CATALOG`); una coincidencia exacta corregida abre una denuncia de calidad de catálogo y nunca edita el catálogo | [`SubmitWineLabelScanFeedbackCommandHandler.java`](../../../../backend/src/main/java/com/vinnot/wine/application/command/handler/SubmitWineLabelScanFeedbackCommandHandler.java) |
| Límites de uso | Por usuario: 60 consultas por minuto al catálogo y 1500 por día ([cupo diario del catálogo](../../backend/architecture/security-and-authorization.md#cupo-diario-del-catálogo): al superarlo, 429 y se bloquea la cuenta con sesión), 30 escaneos por hora y 10 propuestas o fotos por día | [`RateLimitPolicyResolver.java`](../../../../backend/src/main/java/com/vinnot/shared/infrastructure/security/RateLimitPolicyResolver.java) |
| Propuestas | Solo se publican sin revisión cuando reconocimiento, deduplicación y moderación son seguros | [Vinos propuestos](submissions.md) |

## Estados de un vino propuesto

```mermaid
stateDiagram-v2
    [*] --> PENDING: la persona lo propone
    PENDING --> APPROVED: nuevo y seguro
    PENDING --> DUPLICATE: ya existe
    PENDING --> NEEDS_REVIEW: dudoso o incompleto
    NEEDS_REVIEW --> APPROVED: lo aprueba un administrador
    NEEDS_REVIEW --> DUPLICATE: lo une a un vino existente
    NEEDS_REVIEW --> REJECTED: lo rechaza
    NEEDS_REVIEW --> CHANGES_REQUESTED: pide correcciones
```

[Ver diagrama de «Estados de un vino propuesto» completo](https://images.vinnot.com/docs/diagrams/v1/es/modules-wines-readme-f99b0a7f84c9.svg)

## Dónde vive

| Parte | Ubicación |
|---|---|
| API | [`WineReadController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineReadController.java), [`WineLabelScanController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineLabelScanController.java), [`WineSubmissionController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineSubmissionController.java), [`GrapeTypeController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/GrapeTypeController.java) y, para el equipo, [`WineWriteController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineWriteController.java), [`WineSubmissionAdminController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineSubmissionAdminController.java) y [`WineCatalogSuggestionAdminController`](../../../../backend/src/main/java/com/vinnot/wine/infrastructure/web/controller/WineCatalogSuggestionAdminController.java) |
| Web | Páginas en [`pages/wines`](../../../../frontend-react/src/presentation/pages/wines/) |
| App | Pantallas en `frontend-mobile/app/(app)/(tabs)/wines`, lógica en [`features/wine`](../../../../frontend-mobile/src/presentation/features/wine/) y cámara en [`device/camera`](../../../../frontend-mobile/src/infrastructure/device/camera/) |

## Datos

Tablas creadas en `V1__baseline_schema.sql` y ampliadas por los índices de
búsqueda (`V3`, `V4`, `V14`, `V15`, `V16`, `V61`, `V85`, `V86`, `V90`, `V100`; `V104` agregó dos índices
de nombres normalizados y `V105` los quitó), la versión del catálogo (`V19`), las propuestas
(`V10`, `V41`), el escaneo de etiquetas (`V91`, `V92`), las sugerencias de catálogo (`V107`, `V109`)
y los porcentajes de uvas y la altitud del viñedo (`V108`).

```mermaid
erDiagram
    wineries ||--o{ wines : produce
    countries ||--o{ regions : contiene
    countries ||--o{ wines : origen
    regions ||--o{ wines : origen
    wines ||--|| wine_catalog_search : indexa
    users ||--o{ wine_submissions : propone
    wines ||--o{ wine_submissions : resulta
    wines {
        uuid id PK
        uuid winery_id FK
        varchar name
        int vintage
        varchar wine_type
        jsonb grapes
        text description_es
        text description_en
        numeric alcohol_content
        numeric rating_average
        int rating_count
        boolean is_featured
        boolean is_active
        uuid created_by
        uuid region_id FK
        uuid country_id FK
        bigint revision
    }
    wine_catalog_search {
        uuid wine_id PK,FK
        tsvector search_vector
        text search_text
    }
    grape_types {
        uuid id PK
        varchar name
        varchar name_es
        boolean is_active
    }
    wine_types {
        uuid id PK
        varchar code
        varchar name_es
        varchar name_en
        boolean active
        int sort_order
    }
    wine_submissions {
        uuid id PK
        uuid submitted_by FK
        varchar wine_name
        varchar winery_name
        varchar status
        varchar review_reason
        uuid matched_wine_id FK
        uuid created_wine_id FK
        uuid winery_id FK
    }
```

[Ver diagrama de «Vinos · Datos» completo](https://images.vinnot.com/docs/diagrams/v1/es/modules-wines-readme-9ec83ebea7f5.svg)

`grape_types` y `wine_types` son catálogos de referencia sin relación directa:
`wines.grapes` guarda los nombres de las uvas y `wines.wine_type` el código del
tipo.
Desde #568, `wines.grape_composition` (fuera del diagrama) guarda el porcentaje de
cada uva cuando se conoce, con los mismos nombres en el mismo orden que `grapes`, y
`wines.vineyard_altitude_min_m` / `_max_m` la altitud de los viñedos propios del vino
([modelo de datos](../../backend/data/database-model.md)).

La búsqueda, el escaneo de etiquetas y las sugerencias de catálogo suman cinco estructuras, fuera del diagrama:

| Tabla o columna | Contenido |
|---|---|
| Funciones de búsqueda de `V90` | `catalog_search_unaccent` (envoltorio `IMMUTABLE` de `unaccent`) y las funciones que construyen los modelos de lectura de búsqueda `wine_catalog_search` y `wine_catalog_filter_search` (`V86`, texto más los atributos de filtro en un único índice GIN), que guardan el texto sin tildes y en minúsculas; las filas indexadas antes las reescribe `CatalogSearchAccentNormalizer`, primero 60 s después del arranque y luego cada hora hasta que una pasada no encuentra nada pendiente |
| `wine_image_embeddings` (`V91`) | Un vector por vino cuya imagen de etiqueta aloja Vinnot: `wine_id` (clave primaria, `ON DELETE CASCADE`), `image_url`, `model`, `dimensions`, `scale` y `embedding` (bytes int8); índice parcial `idx_wines_hosted_label_image` sobre `wines` |
| `wine_label_scans` (`V92`) | Suma `barcode`, `feedback` (`CONFIRMED`, `CORRECTED` o `NOT_IN_CATALOG`), `feedback_wine_id` y `feedback_at` |
| `wine_barcode_confirmations` (`V92`) | Una confirmación por miembro y código (clave primaria `(barcode, user_id)`, vale la última) con `wine_id` y `confirmed_at` |
| `wine_catalog_suggestions` (`V107`, `V109`) | Valores que la investigación con Gemini propone para las uvas, la región, el país o la altitud que le faltan a un vino: `field`, `proposed_value`, `proposed_composition`, `proposed_altitude_min_m` / `_max_m`, las `sources` verificadas, `confidence` (`HIGH` o `MEDIUM`), `status` (`PENDING`, `APPROVED` o `REJECTED`) y el registro de revisión; como máximo una pendiente por vino y campo. Una sugerencia nunca cambia el vino hasta que el equipo la aprueba ([UC-ADM-16](../admin/use-cases/uc-adm-16-review-catalog-suggestions.md), [investigación](../ai/architecture.md#sugerencias-de-catálogo-para-datos-faltantes)) |

Ver [Modelo de base de datos](../../backend/data/database-model.md) y [Arquitectura](architecture.md#precisión-del-escaneo-de-etiquetas).
