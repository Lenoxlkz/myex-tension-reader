# Olympus (es) — enchufado al OpenAPI saneado del HAR real

Estado: **enchufado, sin publicar**. `publish: false`,
`baseUrl = https://zonaolympus.unlimitedcalculators.com` (host dominante
del HAR: 71 llamadas frente a 53 de su espejo `olympusxyz.com`; misma
API). Cliente y DTO generados con `scripts/openapi-to-kotlin.py` desde
el OpenAPI saneado de rae-web (13 paths) en `generated/`, adaptador en
`api/GeneratedOlympusApiAdapter.kt`. Ninguna cookie/token del HAR vive
aquí: se ignoraron, no se usaron y se limpiaron.

## Limitación mayor: sin cuerpos de respuesta

El HAR traía **0/193 cuerpos de respuesta** (el exportador omitió
`content.text`), así que el OpenAPI no declara esquemas de respuesta,
el cliente generado devuelve el cuerpo crudo y el adaptador parsea de
forma genérica/tolerante (`OlympusResponseParser`), fallando en voz
alta si no reconoce la forma. Las fixtures de `src/test` siguen siendo
**sintéticas** (no existen respuestas saneadas que usar). Al recapturar
con cuerpos: regenerar, sustituir el parser por DTOs reales y las
fixtures sintéticas por respuestas saneadas.

## Cableado (solo lo capturado en el HAR)

| Flujo | Endpoint real |
|---|---|
| Populares | `GET /api/rankings?page&period=total_ranking` |
| Ranking | `GET /api/rankings?page&period=total_ranking\|monthly_ranking` (únicos periodos vistos; otro falla en voz alta) |
| Recientes | `GET /api/new-chapters?page` (existe también `/api/last-chapters`) |
| Catálogo | `GET /api/series?direction=asc&type=comic&page[&genres][&status]` vía `catalog()` del adaptador |
| Capítulos | `GET /api/series/{slug}/chapters?direction=desc&type=comic&page` (novelas: `type=novel`, aún sin forma de saberlo) |
| Búsqueda con texto | solo filtro local sobre populares/recientes/ranking (`searchStrategies: ["LOCAL_FILTER"]`) |

## No cableado (falla en voz alta, sin endpoints inventados)

Búsqueda del sitio, predictiva/autocompletado, detalle de serie (sin
`GET /api/series/{slug}` en el HAR; ¿SSR?), páginas del lector,
tendencia (sin endpoint propio; el ranking mensual es lo más cercano)
y login (auth por cookie de sesión; login no capturado). Todo eso
espera recaptura: cuerpos de respuesta primero, luego búsqueda +
predictiva tecleando, ficha, lector pasando páginas y login completo.

## Compilación

Sin compilación Kotlin demostrada todavía: el workflow manual
`.github/workflows/compilacion.yml` (checkout keiyoushi fijado + sync +
`assembleDebug`) ya tiene el YAML corregido, pero es
`workflow_dispatch` y aún no se ha disparado (el conector de Muse no
puede disparar workflows). Falta que Abraham lo corra en Actions con
`extension = extensiones/es/olympus` (y la demo). Hasta que ese run
quede verde, este PR no se mergea y la extensión no se publica.
