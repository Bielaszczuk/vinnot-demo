# Investigación de altitud de viñedos por región

`scripts/region-altitude` investiga el rango de altitud de los viñedos de cada región
vitivinícola con Gemini y grounding de Google Search, verifica cada fuente
descargándola y escribe un CSV de revisión. Nada llega a la base hasta que una persona
aprueba filas y se mergea una migración Flyway generada a partir de ellas. Es tooling
operativo local, fuera de los procesos de Vinnot, y usa sólo la biblioteca estándar de Python.

## Camino rápido

1. Exportar las regiones de producción, ordenadas por cantidad de vinos, a un CSV con
   `region_id,country_code,country_name,region_name,wine_count`.
2. Ejecutar `research` (retoma al reejecutar y se detiene en el presupuesto diario).
3. Copiar el CSV de revisión, revisar filas y escribir `yes` en `approved` en cada fila a sembrar.
4. Ejecutar `to-sql` sobre la copia revisada y pegar la salida en una migración nueva.
   `V<next>` es el número siguiente a la última migración; la primera carga revisada fue
   `V111__seed_region_altitude_ranges.sql`.

```bash
export PYTHONPATH=scripts/region-altitude/src
python3 -m region_altitude research --input regions.csv --output altitude-review.csv
python3 -m region_altitude to-sql --input altitude-reviewed.csv --output V<next>__region_altitude_ranges.sql
```

Conservar CSV, estado y clave fuera de Git, en una carpeta con permisos 0700.

## Opciones de research

| Opción | Default | Significado |
|--------|---------|-------------|
| `--key-file` | `~/vinnot-local-tools/catalog-research/gemini.key` | Archivo con la API key de Gemini (permisos 0600). La clave viaja sólo en el header `x-goog-api-key`; nunca se imprime, registra ni guarda. |
| `--model` | `gemini-3.8-flash` | Modelo de Gemini para `generateContent` con la herramienta `google_search`. |
| `--limit` | ninguno | Regiones a procesar en esta corrida. |
| `--min-wines` | `0` | Omite regiones con menos vinos. |
| `--max-requests` | `1500` | Pedidos a Gemini por día UTC, reintentos incluidos, compartidos entre corridas mediante el archivo de estado. |
| `--delay` | `1.0` | Segundos entre regiones. |
| `--attempts` | `4` | Intentos ante 429, 5xx y errores de red, con backoff exponencial y `Retry-After`. |
| `--state` | `<output>.state.sqlite` | Archivo de progreso. Las reejecuciones omiten filas terminadas y reintentan las `error`. |

Códigos de salida: `0` terminó o alcanzó el presupuesto diario; `1` entrada inválida,
clave ausente, 429 persistente o problema de clave o modelo (401/403/404); `2` HTTP 402,
créditos prepagos agotados. Las filas terminadas siempre se conservan y el CSV se
reescribe de forma atómica.

## Cómo se decide cada fila

El modelo debe responder sólo JSON:
`{"min_m", "max_m", "typical_m", "dispersed", "source_urls", "note"}`. El endpoint con
grounding no devuelve `groundingMetadata`, así que ninguna URL se acepta sin descargarla.

| Paso | Regla |
|------|-------|
| Parseo | Un único objeto JSON, se admiten bloques de código. Enteros 0..6000, `min_m <= max_m`, `typical_m` dentro del rango; un solo extremo significa min = max. Cualquier otra cosa es una fila `error`. |
| Descarga | Sólo https en el puerto 443, sin credenciales en la URL, toda respuesta DNS debe ser pública (sin direcciones privadas, loopback, link-local ni CGNAT), conexión fijada a la dirección validada, redirecciones revalidadas, timeout de 8 s, tope de 2 MB, sólo HTML o texto plano. |
| Verificación | El texto de la página (sin etiquetas, sin distinguir acentos ni mayúsculas) nombra la región y menciona al menos un número informado junto a una unidad de altitud: m, msnm, m.s.n.m., masl, metros, meters, metres, o ft/feet/pies convertidos a metros. |

| Estado | Significado |
|--------|-------------|
| `verified` | Números válidos y al menos una fuente verificada. |
| `unverified` | Números sin fuente verificada: sólo para revisión, nunca se siembran. |
| `dispersed` | Pseudo-región o viñedos demasiado dispersos para un rango (por ejemplo "Wine of Argentina"). |
| `no_answer` | El modelo no encontró un dato confiable. |
| `error` | Falla de API o de parseo; la próxima corrida la reintenta. |

`needs_review` indica por qué una fila verificada requiere más atención: `single_source`,
`wide_range` (más de 1.200 m), `sources_disagree` (una fuente muestra cerca del nombre
de la región una cifra a más de 250 m fuera del rango) o `range_unconfirmed` (ninguna
fuente menciona el mínimo o el máximo).

## Revisión y siembra

- Revisar una copia del CSV: una reejecución reescribe la salida de research.
- Abrir todas las fuentes de las filas marcadas en `needs_review` y de toda fila
  `unverified` antes de confiar en ellas. Corregir números o fuentes en la copia cuando
  las páginas digan otra cosa.
- Las filas `approved=yes` necesitan `min_m` y `max_m` enteros, un `typical_m` opcional
  dentro del rango y al menos una URL https en `verified_sources`. Si una fila aprobada es
  inválida, `to-sql` no escribe nada y lista todas las filas inválidas.
- La salida asigna `altitude_min_m`, `altitude_max_m`, `altitude_typical_m` y
  `altitude_sources` (array JSON de URLs) por id de región. `average_altitude_m` de V106 se mantiene.

## Datos sembrados

`V111__seed_region_altitude_ranges.sql` siembra 425 de las 479 regiones con más vinos
(cerca del 80% del catálogo). Cada fila cita al menos una página que indica sus cifras:

- Páginas de zona de World Winery Map: los viñedos que mapea, medidos contra el DEM de
  Copernicus; `typical_m` es la mediana ("half of them above"). Cuando la zona tiene otro
  nombre (por ejemplo Toscana y Tuscany), `needs_review` dice `name_mismatch`.
- Filas investigadas con esta herramienta, e investigación web manual revisada con el mismo
  verificador.

Las otras 54 regiones quedan en NULL: designaciones genéricas, regiones sin un rango de
viñedos publicado y filas cuyas cifras ninguna página descargada confirmó.

## Costo

El grounding con Google Search en proyectos pagos incluye 5.000 pedidos gratis por mes
y luego cuesta USD 14 cada 1.000 pedidos, más los tokens del modelo
([precios de la API de Gemini](https://ai.google.dev/gemini-api/docs/pricing)). Cada
intento, reintentos incluidos, cuenta para `--max-requests`; revisar el uso del mes en
Google AI Studio antes de subirlo.

## Tests

```bash
python3 -m venv "$(mktemp -d)/venv"   # fuera del worktree
<venv>/bin/pip install "pytest>=9,<10"
<venv>/bin/python -m pytest scripts/region-altitude
```

Los tests reemplazan Gemini, DNS y cada página por stubs; los sockets están bloqueados.
