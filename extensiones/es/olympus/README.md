# Olympus (es) — esqueleto listo para enchufar el OpenAPI saneado

Estado: **esqueleto sin datos reales**. `publish: false`, `baseUrl` es un
placeholder (`https://example.com`), los DTO son placeholders tipados y las
fixtures son sintéticas. Ningún endpoint, selector, cookie ni token real
vive aquí: todo eso llega con el OpenAPI saneado que rae-web genere desde
el HAR de Olympus (las cookies/tokens del HAR se ignoran, no se usan y se
limpian; nunca se commitean).

## Qué ya está hecho

- `OlympusSource` (KeiSource, `@Source`): populares, recientes, ranking,
  tendencia, búsqueda, detalle, capítulos y páginas delegando en
  `api/OlympusApi.kt` y mapeando con `mapper/Mappers.kt`. `name`/`lang`/
  `baseUrl` los genera el DSL `keiyoushi { source { ... } }` al sincronizar
  en el monorepo fijado; no se declaran en la clase.
- Cadena de búsqueda `API -> PREDICTIVE -> WEB_HTML -> LOCAL_FILTER`
  (`search/Search.kt`), con sesión/Cloudflare propagados y el resto de
  errores pasando a la siguiente estrategia.
- Mapeadores DTO -> `SManga`/`SChapter`/`Page` y sugerencias predictivas,
  probados con fixtures sintéticos por flujo en `src/test`.
- `PlaceholderOlympusApi`: falla en voz alta (`ApiException.NotWired`) en
  vez de inventar datos, hasta que se enchufe el cliente generado.

## Enchufado cuando llegue el OpenAPI saneado

1. Generar cliente y DTOs tipados (sin secretos; el script se detiene si
   detecta alguno):

   ```bash
   python3 scripts/openapi-to-kotlin.py \
       --openapi <olympus-openapi-saneado.json> \
       --package eu.kanade.tachiyomi.extension.es.olympus \
       --out-dir extensiones/es/olympus/src/main/kotlin/eu/kanade/tachiyomi/extension/es/olympus
   ```

   Eso crea `generated/GeneratedDtos.kt` y `generated/GeneratedApi.kt`.
2. Implementar el adaptador descrito en
   `api/GeneratedOlympusApiAdapter.kt`: convierte los DTO generados a los
   DTO placeholder de `dto/Dtos.kt` (renombrando campos con la forma real:
   envoltorios `data`/`results`, paginación `hasNext`/`next`, ids numéricos
   o slug, fechas en segundos/milisegundos/ISO). Si un flujo no existe en
   el OpenAPI (p. ej. sin ranking), el adaptador devuelve lista vacía o
   quita la estrategia de `SearchConfig`/`extension.json`.
3. Cambiar una sola línea en `OlympusSource`: `PlaceholderOlympusApi(...)`
   por `GeneratedOlympusApiAdapter(GeneratedApi(baseUrl, client))`.
4. Sustituir en `extension.json` el `baseUrl` placeholder por el servidor
   del OpenAPI saneado y confirmar `contentWarning`/`nsfw` reales.
5. Ajustar lo que el OpenAPI no dice: selectores HTML reales de
   `ScrapingFallback` (solo si hace falta el fallback web), nombres de
   parámetros de filtros en `Filters.kt`, y si detalle/capítulos/páginas
   se piden por slug o por id numérico (hoy `OlympusSource.idFromUrl`
   extrae el último segmento de la URL que construyen los mapeadores).
6. Reemplazar las fixtures sintéticas por respuestas saneadas de cada
   flujo y ajustar los tests; compilar en Actions con el workflow de
   `docs/COMPILACION.md` (checkout keiyoushi fijado + sync +
   `assembleDebug` + artefacto) y probar el APK en Mihon.
7. Solo para publicar: `publish: true`, `versionName`/`apk` reales en
   `extension.json`, APK firmado con la clave de Abraham y `repo.json`
   con `signingKeyFingerprint` (ver `docs/COMPILACION.md`).
