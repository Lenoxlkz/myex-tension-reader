# Búsqueda: la cadena de estrategias

No todos los sitios tienen endpoint clásico de búsqueda. Muchos solo
tienen el **buscador predictivo/instantáneo** de su cabecera: mientras
escribes, el sitio pide un JSON de sugerencias y las muestra al momento.
Ese mismo JSON sirve como resultados de búsqueda en Mihon, aunque no
exista `/api/search`.

Por eso `getSearchMangaList` no llama a un solo endpoint: recorre una
**cadena de estrategias** (`search/Search.kt`), configurable por
extensión en `SearchConfig` y declarada en su `extension.json`:

1. **API** — endpoint de búsqueda del sitio (`/api/search?q=`), con
   filtros y paginación. La mejor opción cuando existe.
2. **PREDICTIVE** — endpoint de sugerencias del buscador en vivo
   (`/api/search/suggest?q=`, ajusta ruta y parámetro al real: `q`,
   `query`, `term`, `keyword`...). Las sugerencias se mapean a
   resultados con `SuggestionDto` → `toSummaryOrNull()`. Sin paginación
   real: devuelve lo que el sitio sugiera, normalmente 5–20 obras.
3. **WEB_HTML** — FALLBACK marcado: la página web de búsqueda del sitio,
   parseada con jsoup en `ScrapingFallback.extractSearchResults`.
4. **LOCAL_FILTER** — último recurso: filtrar localmente, sin tildes,
   sobre populares/recientes/ranking/tendencia. **Límites:** solo
   encuentra lo que esas listas traigan en las páginas consultadas
   (`localFilterPages`); no es búsqueda del sitio y puede no encontrar
   obras que sí existen.

Reglas de la cadena:

- Se queda con la primera estrategia que devuelva resultados.
- Un error de una estrategia (404, respuesta no reconocida) pasa a la
  siguiente; **sesión requerida y desafío Cloudflare se propagan**,
  porque otra vía no los resuelve.
- Deja en `SearchConfig` solo las estrategias que el sitio tenga de
  verdad: si no hay API de búsqueda, quita `API` y empieza en
  `PREDICTIVE`.

## Qué capturar en el HAR para esto

Además del flujo «Búsqueda» de [HAR.md](HAR.md), captura el buscador en
vivo: escribe despacio en la cabecera del sitio y anota la petición que
se dispara al teclear (ruta, parámetro, forma del JSON de sugerencias).
Esa es la que alimenta `PREDICTIVE`. Saneado obligatorio, como siempre:
cookies/tokens se ignoran, no se usan, se limpian y nunca se commitean.

> Patrón real: si el sitio no tiene buscador ni predictiva pero sí un
> endpoint con todo el catálogo, la búsqueda es el filtro local sin
> tildes sobre esa lista cacheada (`search/CatalogoLocal.kt` en la
> demo). Ver docs/PATRONES.md.
