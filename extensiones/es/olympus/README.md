# Olympus (es) — detalle y páginas enchufados (HAR v2)

Estado: **enchufado, sin publicar**. `publish: false`,
`baseUrl = https://zonaolympus.unlimitedcalculators.com`.
Cliente y DTO en `generated/` desde `openapi.json` (saneado: HAR v2
con cuerpos + paths v1 sin cuerpos), adaptador en
`api/GeneratedOlympusApiAdapter.kt`, payload SSR en
`api/NuxtPayload.kt`. Ninguna cookie/token de los HAR vive aquí: se
ignoraron, no se usaron y se limpiaron.

## Cableado con evidencia

| Flujo | Evidencia |
|---|---|
| Populares = ranking | `GET /api/rankings?period=total_ranking` (misma página/endpoint, confirmado por Abraham; `monthly_ranking` otro periodo). DTO real desde cuerpos HAR inicio→ranking, paginación en la raíz, portadas olympusxyz 360 |
| Recientes | `GET /api/new-chapters?page` (sin cuerpo v2: puente) |
| Catálogo | `GET /api/series?direction&type&page[&genres][&status]` vía `catalog()` (sin cuerpo v2: puente) |
| Capítulos | `GET /api/series/{slug}/chapters?page&direction&type`, DTO real `data[]/meta{current_page,last_page,...}`, pagina por meta, fecha ISO, número desde `name` |
| Detalle | SSR `GET /series/{type}-{slug}`, payload devalue `__NUXT_DATA__` → título, sinopsis, portada absoluta, géneros, estado (`Activo`→en curso). No existe API de detalle |
| Páginas | SSR `GET /series/{type}-{slug}/capitulo/{name}` (último segmento = nombre/número del capítulo, no su id interno), `chapter.pages` URLs absolutas tal cual |
| Búsqueda | El sitio **no tiene buscador ni predictiva** (confirmado). Diseño: `GET /api/series/list` (catálogo completo, DTO real, cacheado) + filtro local por texto sin tildes. Solo cómics |

Decisiones documentadas:

- `team` del payload es el equipo de scanlation, **no** autor/artista:
  no se mapea como crédito.
- Tendencia no existe como lista propia; no se disfraza el ranking
  mensual. Predictiva y búsqueda HTML tampoco existen: no es falta
  de captura.
- Filtros de orden/estado declarados pero aún sin efecto: la lista
  no trae estado/géneros y `/api/genres-statuses` no tiene cuerpo
  capturado.
- Novelas: lector y detalle de novela sin capturar; la búsqueda
  filtra `type=comic` y los capítulos piden `type=comic`.
- `openapi.json` desvía una cosa del generado por rae-web:
  `meta.from/to/read_total` nullable (paginador vacío), y quita los
  `securitySchemes` (solo nombres, sin valores).

## Qué falta capturar

Cuerpos de catálogo/géneros/new-chapters (para retirar el
parser puente), `last-chapters` con datos, novela (detalle/lector),
última página de capítulos y login si algún día hace falta auth.

## Compilación

Sin compilación Kotlin demostrada todavía en CI. Formato verificado
localmente con ktlint 1.8.0 (versión del pin keiyoushi) y el
`.editorconfig` de keiyoushi: demo y olympus sin violaciones.
Siguiente paso (Abraham, en Actions, workflow manual
`compilacion.yml`): correr primero `extensiones/es/demo` y, si queda
verde, `extensiones/es/olympus`. Hasta ese run verde + prueba del
APK en Mihon, este PR no se mergea y la extensión no se publica.
