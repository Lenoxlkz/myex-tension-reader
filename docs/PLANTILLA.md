# Plantillas de extensiones Mihon

Plantilla Kotlin en capas para crear extensiones de Mihon con **cliente
API propio**, sin depender al 100 % del scraping de HTML. Sigue las
convenciones modernas del ecosistema (base `KeiSource`, OkHttp,
`kotlinx.serialization`), tomando como referencia de estructura
[keiyoushi/extensions-source](https://github.com/keiyoushi/extensions-source),
sin copiar código de extensiones concretas de sitios.

## Organización del repo

```
raíz (main)
├── extensiones/
│   └── <idioma>/                 # es, en, pt...
│       └── <extension>/          # carpeta por extensión
│           ├── build.gradle.kts  # su propio módulo y versión
│           ├── extension.json    # nombre, idioma, baseUrl, búsqueda
│           └── src/              # su código y pruebas, sin pisar a nadie
├── docs/                         # HAR.md, BUSQUEDA.md
├── scripts/                      # generador y detección para CI
└── .github/workflows/            # CI por extensión + compilación
```

Esta organización hace el trabajo más eficiente: CI verifica **solo la
extensión que cambió** (matriz por carpeta, ver
`scripts/changed-extensions.py`), cada extensión lleva su versión y
archivos propios, y `settings.gradle.kts` descubre los módulos solo.

La extensión de referencia es `extensiones/es/demo` (datos ficticios,
`example.com`, ningún sitio real), actualizada con los patrones reales
de la primera extensión publicada (Olympus Scanlation, 2026-12-27):
compatibilidad de source ID con keiyoushi, versionado 1.6.x, icono
del logo del sitio, portadas contra host público, detalle/lector SSR
con payload Nuxt, búsqueda local con catálogo cacheado, DTOs desde
HAR con cuerpos y formato spotless. Detalle en
[docs/PATRONES.md](PATRONES.md).

## Arquitectura de cada extensión

```
src/main/kotlin/.../<extension>/
├── <Nombre>Source.kt      # Source delgada sobre KeiSource: delega
├── api/
│   ├── ApiClient.kt       # Endpoints, headers, paginación, reintentos
│   ├── CoverUrl.kt        # Portadas: host público, no espejo con 403
│   ├── NuxtPayload.kt     # Detalle/lector SSR: payload __NUXT_DATA__
│   ├── ApiErrors.kt       # Errores tipados (red, HTTP, sesión, CF)
│   └── Session.kt         # Sesión/Cloudflare separados, sin credenciales
├── dto/Dtos.kt            # DTOs tolerantes (ver abajo)
├── mapper/Mappers.kt      # DTO -> SManga/SChapter/Page, filtro local
├── search/Search.kt       # Cadena de estrategias de búsqueda
├── search/CatalogoLocal.kt # Sin buscador: catálogo cacheado + filtro
├── Filters.kt             # Orden (incl. ranking/tendencia), estado
├── Preferences.kt         # Espejo, idioma
└── ScrapingFallback.kt    # Fallback de scraping, marcado y aislado
```

- **DTOs** para populares, recientes, ranking, tendencia, búsqueda,
  sugerencias predictivas, detalle, capítulos y páginas. Tolerantes:
  campos desconocidos se ignoran y lo opcional tiene defecto.
- **Búsqueda en cadena** (`docs/BUSQUEDA.md`): endpoint API →
  buscador predictivo/instantáneo del sitio → HTML de búsqueda →
  filtro local sobre las listas. Configurable por extensión, porque
  muchos sitios no tienen endpoint de búsqueda pero sí sugerencias
  en vivo al teclear.
- **Sin credenciales en código.** El scraping es fallback marcado.
- **Pruebas con fixtures saneados** en `src/test/resources/fixtures/`.

## Crear una extensión nueva

```bash
python3 scripts/new-extension.py --name "Mi Sitio" --lang es \
    --package misitio --base-url https://ejemplo.com
```

Crea `extensiones/es/misitio/` renombrando paquete, clase y `baseUrl`.
Después: endpoints en `ApiClient.kt`, DTOs a la respuesta real, cadena
de búsqueda según el sitio y mapeadores.

## HAR: flujos y saneado obligatorio

Captura: populares, recientes, ranking, tendencia, búsqueda, **buscador
predictivo al teclear**, detalle, capítulos y páginas. Las cookies y
tokens que traiga un HAR se **ignoran, no se usan y se limpian**; nunca
se commitea un HAR. Detalle en [docs/HAR.md](docs/HAR.md).

## Actions en vez de Java/SDK local

Sin PC no pasa nada: GitHub Actions hace el trabajo.

- **`ci.yml`** (cada push/PR): detecta extensiones cambiadas y verifica
  cada una en su propio job — estructura, `extension.json`, fixtures
  JSON y que no haya HAR/cookies/tokens — más el generador de
  extensiones.
- **`compilacion.yml`** (manual, pestaña Actions): JDK 17 + Android SDK
  en el runner y `testDebugUnitTest` del módulo elegido.

> Honestidad: `KeiSource` vive en el monorepo keiyoushi/extensions-source
> (`core/`, `compiler/` KSP y el plugin `kei.plugins.extension`), no como
> dependencia pública. La compilación real sincroniza la extensión dentro
> de un checkout fijado de ese monorepo con `scripts/sync-keiyoushi.py` y
> compila ahí; ver docs/COMPILACION.md, incluido el cambio de workflow
> pendiente de aplicar a mano. Firmas y modelos (`keiyoushi.source.model.*`,
> `@Source`) verificados contra el pin el 2026-12-27.

## Pipeline HAR -> extensión

HAR guiado (docs/HAR.md) -> rae-web genera OpenAPI saneado ->
`scripts/openapi-to-kotlin.py` genera DTOs y cliente Kotlin tipados ->
mapeadores y cadena de búsqueda de la plantilla -> sincronizar en
keiyoushi y compilar APK. Pruebas del pipeline:
`python3 scripts/test_pipeline.py`. Índice de publicación:
`scripts/generate-index.py` (la demo lleva `publish: false`).
