# Patrones reales (aprendidos de la primera extensión)

Todo esto salió de construir y publicar Olympus Scanlation
(2026-12-27), la primera extensión real de esta plantilla, probada
en Mihon por Abraham: populares, recientes, búsqueda, detalle,
lector, portadas y reconexión de biblioteca. La demo
(`extensiones/es/demo`) trae el código genérico de estos patrones
con datos ficticios y tests (`PatronesRealesTest`).

## Compatibilidad con una extensión existente (Keiyoushi)

Si el sitio ya tiene extensión en keiyoushi y queremos que las obras
que el usuario ya tiene en biblioteca se reconecten sin volver a
copiarlas, hay que igualar el **source ID**. Mihon lo calcula así:

```
source ID = MD5("<nombre>/<lang>/<versionId>")  (primeros 8 bytes, signo limpio)
```

- Buscar la extensión en keiyoushi/extensions-source
  (`src/<lang>/<carpeta>`): nombre visible, `lang`, `versionId` y
  paquete (`eu.kanade.tachiyomi.extension.<lang>.<pkgName>`).
- Igualar los cuatro en `extension.json` (`name`, `lang`,
  `versionId`, `package`); `scripts/sync-keiyoushi.py` ya pasa
  `versionId` y `pkgName` al DSL de KeiSource.
- Verificado con Olympus: "Olympus Scanlation"/es/3 da el mismo ID
  que la de keiyoushi y la biblioteca se mudó sin dañar nada.
- La firma sigue siendo distinta: Android no deja actualizar encima
  del APK de keiyoushi. El proceso es desinstalar la anterior e
  instalar la nuestra; las entradas de biblioteca se reconectan por
  source ID. Avisarlo en el README de la extensión.

## Versionado

- El `versionName` lleva prefijo de librería obligatorio: **1.6.x**.
  Mihon lee la versión de librería de ahí; un 0.0.1 se leería como
  librería 0.0 y Mihon rechazaría la extensión.
- El versionado propio va en el tercer número y en `versionCode`,
  que arranca en 1: primera versión propia = 1.6.1, luego 1.6.2...
- Cada cambio que llegue a usuarios sube `versionCode` en
  `extension.json` y se re-corre el workflow de publicación.
- Bajar de versión o cambiar de paquete exige desinstalar la
  instalada; no hay actualización hacia atrás.

## Icono desde el logo del sitio

- Usar el logo oficial del sitio (favicon grande o logo del header,
  p. ej. `olympus-logo-180.webp`) como `ic_launcher.png` en
  `src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/`
  (48/72/96/144/192 px). Verificarlo visualmente: fondo transparente
  o que combine, sin recortes raros en círculo.

## Portadas: host público, no espejo con sesión

- El sitio puede dar portadas relativas y el navegador pedirlas al
  espejo donde navega, con sesión. Ese espejo puede dar **403 sin
  sesión** y en Mihon (sin cookies) quedan rotas, aunque en el
  navegador se vean bien.
- Absolutizar contra el **host público** del sitio, reescribir las
  URL absolutas del espejo y subir el tamaño del thumbnail si el
  sitio sirve tamaños (`/img/120/` → `/img/360/`).
- Verificar anónimo (sin cookies, UA tipo Mihon) cada host y tamaño
  antes de fijarlos. Código: `api/CoverUrls.kt` en la demo.

## Detalle y lector SSR (payload Nuxt)

- No todo es API: detalle y páginas pueden vivir solo en el HTML
  renderizado en servidor. Antes de scrapear el DOM, revisar si la
  página trae `<script id="__NUXT_DATA__">`: es JSON estructurado
  (formato devalue) con la ficha o el capítulo completos.
- El devalue es un array plano donde los valores son índices a otros
  elementos, con marcadores de reactividad (`ShallowReactive`...).
  Código genérico: `api/NuxtPayload.kt` en la demo (desenvuelve y
  busca la rama; cada extensión decodifica a sus DTO).
- Si el payload no trae la rama esperada, fallar en voz alta
  (`ApiException.Parse`), nunca devolver vacío silencioso.

## Búsqueda local con catálogo completo

- Hay sitios **sin buscador ni predictiva** (van de la mano). Si
  existe un endpoint que lista todo el catálogo en una respuesta
  liviana (id, título, slug, portada), la búsqueda ES el filtro
  local sin tildes sobre esa lista cacheada, no un último recurso.
- Cachear la lista en memoria con TTL. Código:
  `search/CatalogoLocal.kt` + `filtrarLocal` en la demo.
- Documentar los límites: si la lista no trae géneros/estado, los
  filtros sobre eso no pueden funcionar; dejarlos sin efecto y
  decirlo, no fingir que filtran.

## DTOs reales desde HAR y parser puente

- Capturar el HAR **con cuerpos de respuesta** (ver docs/HAR.md):
  sin cuerpos no hay DTOs de respuesta inferibles, solo inventario
  de rutas.
- Con cuerpos: DTOs `@Serializable` tolerantes (campos desconocidos
  se ignoran, lo opcional con defecto) y fixture saneada por flujo
  (populares/ranking, recientes, detalle, capítulos, páginas).
- Lo no capturado se marca `NotWired` en voz alta o se resuelve con
  un **parser puente** genérico y tolerante, documentado como puente
  hasta capturar el cuerpo real. Nunca inventar endpoints.
- Cookies/sesión del HAR: se ignoran, no se usan, se limpian. Nunca
  salen en clientes, informes ni repos.

## Spotless: el formato que exige keiyoushi

La compilación corre `spotlessKotlinCheck` (ktlint del monorepo).
Regla que más costó: **el valor de un argumento nombrado en la línea
siguiente se alinea con el argumento, sin indentación extra**:

```kotlin
val manga = SManga(
    title = title,
    status =
    when (status) {
        // ...
    },
)
```

Ojo: ktlint CLI y spotless discrepan en esto; manda spotless según
los logs de Actions. Continuación con `?:` lleva un nivel más.

## Publicación (resumen; detalle en docs/PUBLICACION.md)

- Firma propia fuera del repo: keystore en secretos de Actions
  (`KEYSTORE_BASE64`, contraseñas, alias). **PKCS12 ignora un
  `-keypass` distinto al del almacén**: la clave queda protegida con
  la contraseña del almacén, así que al firmar se pasa esa misma
  como contraseña de clave.
- Tienda en la rama `repo`: `index.json` (v2), `index.min.json`
  (legacy) y `repo.json` con `signingKeyFingerprint` (SHA-256 del
  certificado público; puede vivir en el repo, la clave privada no).
- El índice se genera del APK firmado real (`aapt`), no se adivina.
  No se publica índice sin APK firmado real.
