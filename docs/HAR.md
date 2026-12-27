# Guía HAR guiado: captura completa para la primera extensión

Objetivo: un solo HAR (o uno por flujo) con **cuerpos JSON de respuesta**
de todos los flujos, para que la extensión salga completa sin volver a
capturar. Sin PC: navegador móvil con DevTools (Kiwi/Lemur) o el
bookmarklet de captura; exportar HAR con cuerpos incluidos.

## Antes de capturar

- Sesión iniciada solo si el sitio lo exige para leer; si no, captura
  sin cuenta. Las cookies que traiga el HAR se ignoran y se limpian:
  nunca se usan ni se commitean.
- Una pasada limpia por flujo: abrir la vista, esperar a que cargue,
  y anotar qué tocaste. Si el sitio pagina con scroll infinito, baja
  hasta que pida la página 2.

## Flujos, en orden

| # | Flujo | Qué hacer en el sitio | Qué debe traer el HAR |
|---|---|---|---|
| 1 | Populares | Abrir la lista de populares/catálogo y pasar a página 2 | Endpoint, parámetro de página, orden, forma de la lista y si hay `hasNext`/total |
| 2 | Recientes | Abrir últimas actualizaciones, página 2 | Endpoint y paginación; fecha de actualización por obra |
| 3 | Ranking | Abrir ranking y cambiar periodo (día/semana/mes) si existe | Endpoint, parámetro de periodo, rating/posición |
| 4 | Tendencia | Abrir tendencias si el sitio la tiene | Endpoint y ventana de tiempo; si no existe, anotarlo (se omite) |
| 5 | Búsqueda | Buscar un título conocido y otro sin resultados | Parámetro de texto, filtros, paginación, respuesta vacía |
| 6 | Predictiva | Escribir en el buscador de la cabecera letra a letra, sin enviar | Petición al teclear y JSON de sugerencias (id/slug/título/portada) |
| 7 | Detalle | Abrir una obra con descripción, géneros y estado | Cómo se identifica la obra (id o slug), todos los campos |
| 8 | Capítulos | Lista completa de esa obra, orden y paginación si la hay | Número, título, fecha, idioma; si vienen en el detalle, anotarlo |
| 9 | Páginas | Abrir un capítulo y bajar hasta cargar todas las imágenes | Cómo se construye la URL de imagen y si pide headers especiales |

Anota además: dominio base y espejos, si la API vive en otro subdominio,
y cualquier respuesta que no sea JSON (HTML de búsqueda para el
fallback). Si un flujo no existe en el sitio, dilo: la cadena de
búsqueda y los DTO se ajustan a lo que haya, sin inventar endpoints.

## De HAR a extensión

1. Importar el HAR en rae-web (Importar -> Curar -> Generar) y descargar
   el **OpenAPI saneado** (sin credenciales) y, si quieres, el cliente
   Kotlin de referencia.
2. Con ese OpenAPI: `scripts/openapi-to-kotlin.py` genera DTOs y cliente
   tipados (ver docs/COMPILACION.md).
3. Fixtures: recortar cada respuesta al mínimo (1-2 obras, 2 capítulos,
   2 páginas) y guardarlas saneadas en `src/test/resources/fixtures/`.
   Nunca el HAR original en el repo.

## Saneado obligatorio

Un HAR crudo contiene la sesión completa. Antes de compartirlo o derivar
fixtures:

- Borra cabeceras `Cookie`, `Authorization`, `X-CSRF-*` y similares.
- Borra tokens en URLs y cuerpos (query `token=`, JSON `access_token`, etc.).
- Recorta respuestas al mínimo que la prueba necesita.
- Nunca commitees el HAR original; solo fixtures saneados.

Las cookies/tokens de un HAR **se ignoran, no se usan y se limpian**. Si una
prueba de red necesita sesión, se hace en el navegador de quien captura, no
reutilizando credenciales ajenas en código ni en fixtures.

> Patrón real: capturar **con cuerpos de respuesta**; sin cuerpos no
> hay DTOs inferibles. Lo no capturado va `NotWired` o parser puente
> documentado, nunca endpoints inventados. Ver docs/PATRONES.md.
