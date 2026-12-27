# Compilación real con KeiSource y publicación

## Estado honesto (auditoría 2026-12-27)

- `ci.yml` verifica estructura, `extension.json`, fixtures JSON, ausencia
  de HAR/secretos y el generador de extensiones. **No compila Kotlin.**
- `compilacion.yml` (manual) intentaba `testDebugUnitTest` en este repo,
  pero KeiSource no es una dependencia pública: vive en el monorepo
  [keiyoushi/extensions-source](https://github.com/keiyoushi/extensions-source)
  (`core/`, `compiler/` KSP y el plugin `kei.plugins.extension` en
  `gradle/build-logic`). Sin ese monorepo, la demo no compila.
- La integración real y reproducible es: **sincronizar la extensión
  dentro de un checkout fijado del monorepo y compilar ahí** con su
  Gradle. Eso hace `scripts/sync-keiyoushi.py`.

## Pin de keiyoushi

```
KEIYOUSHI_PIN = b7e8d357b1ede708f592bac9c6256c49302af900
```

Commit de `keiyoushi/extensions-source` verificado el 2026-12-27.
Actualizar el pin es un cambio deliberado: sincronizar, compilar la demo
y revisar firmas de `KeiSource`/modelos antes de moverlo.

## Compilar una extensión (en Actions, sin PC)

```bash
git clone https://github.com/keiyoushi/extensions-source.git /tmp/extensions-source
git -C /tmp/extensions-source checkout b7e8d357b1ede708f592bac9c6256c49302af900
python3 scripts/sync-keiyoushi.py \
    --extension extensiones/es/demo \
    --keiyoushi-dir /tmp/extensions-source
cd /tmp/extensions-source
./gradlew :src:es:demo:assembleRelease
```

El APK queda en
`src/es/demo/build/outputs/apk/release/`. La firma release del monorepo
usa `signingkey.jks` + variables `KEY_STORE_PASSWORD`, `ALIAS` y
`KEY_PASSWORD`; sin clave propia, compila `assembleDebug` para probar
instalación local. **La clave de firma de publicación es de Abraham**:
se genera y guarda fuera del repo (secretos de Actions), nunca en código
ni en chat. Mihon 0.20+ exige además `repo.json` con
`signingKeyFingerprint` junto al `index.min.json`.

## Cambio de workflow pendiente (lo aplica Abraham)

La app de Muse en GitHub no tiene permiso de workflows, así que este
cambio no va en el PR: hay que aplicarlo a mano en
`.github/workflows/compilacion.yml`, sustituyendo el paso final
«Pruebas unitarias de la extensión» por:

```yaml
      - name: Checkout keiyoushi fijado
        uses: actions/checkout@v4
        with:
          repository: keiyoushi/extensions-source
          ref: b7e8d357b1ede708f592bac9c6256c49302af900
          path: .keiyoushi
      - name: Sincronizar extensión en el monorepo
        run: |
          python3 scripts/sync-keiyoushi.py \
            --extension "${{ inputs.extension }}" \
            --keiyoushi-dir .keiyoushi
      - name: Compilar APK (debug, sin clave de publicación)
        working-directory: .keiyoushi
        run: |
          MOD=":src:$(echo '${{ inputs.extension }}' | cut -d/ -f2):$(echo '${{ inputs.extension }}' | cut -d/ -f3)"
          ./gradlew "$MOD:assembleDebug" --stacktrace
      - name: Subir APK como artefacto
        uses: actions/upload-artifact@v4
        with:
          name: extension-apk
          path: .keiyoushi/src/**/build/outputs/apk/debug/*.apk
```

Y en `.github/workflows/ci.yml`, para que cada PR demuestre compilación
real, añadir un job equivalente con la demo
(`extensiones/es/demo`) tras el job `plantilla`. Hasta que ese cambio
exista, ningún CI de este repo demuestra compilación Kotlin: el PR de
esta etapa se deja abierto a propósito.

## Pipeline HAR -> extensión

1. Abraham captura el HAR guiado (docs/HAR.md) y lo importa en rae-web
   (Importar -> Curar -> Generar OpenAPI saneado).
2. `python3 scripts/openapi-to-kotlin.py --openapi <openapi.json>
   --package eu.kanade.tachiyomi.extension.es.<sitio>
   --out-dir extensiones/es/<sitio>/src/main/kotlin/eu/kanade/tachiyomi/extension/es/<sitio>`
   genera DTOs y cliente tipados en `generated/`.
3. Se ajustan `ApiClient`/DTO de la plantilla a esos tipos, mapeadores y
   cadena de búsqueda; fixtures saneados por flujo en `src/test`.
4. Sincronizar + compilar como arriba; probar el APK en Mihon.

Pruebas del pipeline (sin red): `python3 scripts/test_pipeline.py`.

## Formato spotless/ktlint

El run de compilación de la demo llegó hasta
`:src:es:demo:spotlessKotlinCheck` y falló por formato. Desde
2026-12-27 demo y olympus (main+test) están formateadas con ktlint
1.8.0 —la versión del pin— y el `.editorconfig` de keiyoushi
(copiado en la raíz de este repo para verificar localmente; al
sincronizar manda el del monorepo). Lo generado por
`openapi-to-kotlin.py` nace ya en ese formato. Verificación local
sin PC de Abraham: JRE + ktlint descargados fuera del repo,
`ktlint "extensiones/**/*.kt"` sin violaciones. Ojo: eso prueba
formato, no compilación; la compilación real sigue siendo el
workflow manual (primero demo, luego olympus).

## Índice de publicación

`scripts/generate-index.py --out index.min.json` genera el índice legacy
solo con extensiones `"publish": true` en su `extension.json` (la demo
lleva `publish: false` y nunca se publica). Antes de la primera
publicación real faltan: APK firmado con clave propia, `versionName`/
`apk` reales en `extension.json`, y `repo.json` con
`signingKeyFingerprint` para Mihon 0.20+.
