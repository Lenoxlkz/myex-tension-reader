# Publicación de extensiones (firma + índice Mihon)

Estado: Olympus probada en Mihon por Abraham (populares, recientes,
búsqueda, detalle, lector y portadas). Falta solo lo que depende de la
clave de firma de Abraham: crearla, firmar el release y publicar el
índice. **Ninguna clave ni contraseña pasa por chat ni por Muse**:
Abraham las crea directo en GitHub Secrets desde el teléfono.

## Diseño elegido

- **Hosting: rama `repo` del mismo repositorio.** Es el patrón estándar
  de los repos de extensiones Mihon y el más simple sin PC: el workflow
  de release commitea ahí `index.json`, `index.min.json`, `repo.json`,
  `apk/<apk firmado>` e `icon/<paquete>.png`. Sin Releases ni Pages que
  mantener aparte.
- **URL para pegar en Mihon** (Ajustes → Navegar → Repositorios de
  extensiones), cualquiera de las dos:
  - `https://raw.githubusercontent.com/Lenoxlkz/myex-tension-reader/repo/index.min.json`
    (legacy; Mihon 0.20+ lee `repo.json` junto a él y sube a la tienda v2)
  - `https://raw.githubusercontent.com/Lenoxlkz/myex-tension-reader/repo/index.json`
    (tienda v2 directa, Mihon 0.20+)
- **Índice**: `scripts/generate-index.py --store-dir` escribe los tres
  archivos. El `versionCode`/`versionName` del índice se leen del APK
  firmado real con `aapt`, no se adivinan: el código que ve Mihon es el
  del APK. `signingKeyFingerprint`/`signingKey` es el SHA-256 del
  certificado público: puede vivir en el repo. La clave privada, no.
- **Versión**: versionado propio desde la primera: `versionCode` 1 en
  `extension.json` → `versionName` 1.6.1 y APK
  `tachiyomi-es.olympusscanlation-v1.6.1-release.apk`. El prefijo 1.6
  es la versión de la librería de extensiones que Mihon lee del
  `versionName`; un 0.0.1 se leería como librería 0.0 y Mihon
  rechazaría la extensión. Cada cambio que llegue a usuarios sube
  `versionCode` en `extension.json` y se re-corre el workflow.
- **Compatibilidad con Keiyoushi**: nombre "Olympus Scanlation",
  lang `es`, `versionId` 3 y paquete
  `eu.kanade.tachiyomi.extension.es.olympusscanlation`, iguales a la
  extensión de keiyoushi, así el source ID coincide
  (1596411039134168890) y las obras ya en biblioteca se reconectan
  sin volver a copiarlas. La firma es distinta: hay que desinstalar
  la de Keiyoushi (o la 1.6.2 anterior) antes de instalar esta.
- **Icono**: logo oficial del sitio (`olympusxyz.com/olympus-logo-180.webp`)
  en `src/main/res/mipmap-*/ic_launcher.png`.
- **PKCS12**: el keystore ignora un `-keypass` distinto al del
  almacén; la clave queda protegida con la contraseña del almacén
  y al firmar se pasa esa misma como contraseña de clave
  (`KEY_PASSWORD` desde `secrets.KEYSTORE_PASSWORD` en el workflow).
- **No se publica índice sin APK firmado real**: hasta correr el
  workflow de release, la rama `repo` no existe y la URL de arriba aún
  no sirve. Eso es honesto a propósito.

## Pasos de Abraham (en orden, desde el teléfono)

### 1. Crear las contraseñas en GitHub Secrets

Repo → Settings → Secrets and variables → Actions → New repository
secret. Crear tres, inventando contraseñas fuertes y guardándolas en un
lugar seguro (si se pierden, no se puede firmar actualizaciones con la
misma clave y Mihon rechazaría el APK nuevo):

- `KEYSTORE_PASSWORD` — contraseña del almacén de claves
- `KEY_ALIAS` — un nombre corto, p. ej. `myex`
- `KEY_PASSWORD` — contraseña de la clave (puede ser la misma que la
  del almacén)

### 2. Crear el workflow de la clave y correrlo una sola vez

Crear el archivo `.github/workflows/crear-clave.yml` en `main` pegando
exacto el YAML de la sección «Workflow A» de abajo. Luego Actions →
**Crear clave de firma** → Run workflow. Al terminar, descargar el
artefacto `keystore-base64`, abrir `keystore-base64.txt` y:

1. Crear un cuarto secreto `KEYSTORE_BASE64` pegando todo el contenido
   del archivo.
2. Guardar ese archivo como respaldo fuera de GitHub (es tu clave
   privada protegida por `KEYSTORE_PASSWORD`).
3. Borrar el artefacto/run si GitHub te deja, y no volver a correr
   este workflow: una clave nueva invalidaría la confianza de Mihon en
   las actualizaciones.

### 3. Crear el workflow de release y correrlo

Crear `.github/workflows/publicar.yml` en `main` pegando exacto el YAML
de la sección «Workflow B». Luego Actions → **Publicar extensión** →
Run workflow, extensión `extensiones/es/olympus`. El workflow compila
`assembleRelease` firmado con tus secretos, genera el índice con el
fingerprint de tu certificado y publica todo en la rama `repo`.

### 4. Probar en Mihon

Pegar en Mihon la URL `index.min.json` de arriba, instalar Olympus
desde el repo y verificar populares/portadas/lector. Nota: la versión
debug instalada a mano tiene otra firma; Android puede pedir
desinstalarla antes de instalar la del repo. Es normal la primera vez.

## Workflow A: `.github/workflows/crear-clave.yml`

```yaml
name: Crear clave de firma (una sola vez)

on:
  workflow_dispatch:

jobs:
  crear-clave:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"
      - name: Generar keystore con los secretos de Abraham
        env:
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: |
          test -n "$KEYSTORE_PASSWORD" && test -n "$KEY_ALIAS" && test -n "$KEY_PASSWORD" || {
            echo "Faltan secretos KEYSTORE_PASSWORD, KEY_ALIAS o KEY_PASSWORD"; exit 1; }
          keytool -genkeypair -v \
            -keystore signingkey.jks \
            -alias "$KEY_ALIAS" \
            -keyalg RSA -keysize 2048 -validity 10000 \
            -storepass "$KEYSTORE_PASSWORD" \
            -keypass "$KEY_PASSWORD" \
            -dname "CN=Lenoxlkz, O=MyEx, C=CR"
          base64 -w0 signingkey.jks > keystore-base64.txt
          echo "Clave creada. Descarga el artefacto, pega su contenido como secreto KEYSTORE_BASE64 y guarda respaldo. No vuelvas a correr este workflow."
      - name: Subir keystore en base64 (descargar ya)
        uses: actions/upload-artifact@v4
        with:
          name: keystore-base64
          path: keystore-base64.txt
          retention-days: 1
```

## Workflow B: `.github/workflows/publicar.yml`

```yaml
name: Publicar extensión

on:
  workflow_dispatch:
    inputs:
      extension:
        description: "Ruta de la extensión, p. ej. extensiones/es/olympus"
        required: true
        default: "extensiones/es/olympus"

permissions:
  contents: write

jobs:
  publicar:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"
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
      - name: Restaurar clave de firma desde secretos
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
        run: |
          test -n "$KEYSTORE_BASE64" || { echo "Falta el secreto KEYSTORE_BASE64"; exit 1; }
          echo "$KEYSTORE_BASE64" | base64 -d > .keiyoushi/signingkey.jks
      - name: Compilar APK release firmado
        working-directory: .keiyoushi
        env:
          KEY_STORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: |
          MOD=":src:$(echo '${{ inputs.extension }}' | cut -d/ -f2):$(echo '${{ inputs.extension }}' | cut -d/ -f3)"
          ./gradlew "$MOD:assembleRelease" --stacktrace
      - name: Generar tienda (índice v2 + legacy + repo.json)
        run: |
          APK=$(find .keiyoushi/src -path '*/build/outputs/apk/release/*.apk' | head -1)
          test -n "$APK" || { echo "No se encontró APK release"; exit 1; }
          BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
          BADGING=$("$BT/aapt" dump badging "$APK")
          PKG=$(echo "$BADGING" | sed -n "s/.*package: name='\([^']*\)'.*/\1/p")
          CODE=$(echo "$BADGING" | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p")
          VNAME=$(echo "$BADGING" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p")
          NAME=$(basename "${{ inputs.extension }}")
          LANG=$(echo '${{ inputs.extension }}' | cut -d/ -f2)
          APK_NAME="tachiyomi-$LANG.$NAME-v$VNAME-release.apk"
          FINGERPRINT=$("$BT/apksigner" verify --print-certs "$APK" \
            | grep -i "SHA-256 digest" | head -1 | awk '{print $NF}' \
            | tr -d ':' | tr '[:upper:]' '[:lower:]')
          test -n "$FINGERPRINT" || { echo "No se pudo leer el fingerprint"; exit 1; }
          mkdir -p /tmp/store/apk /tmp/store/icon
          cp "$APK" "/tmp/store/apk/$APK_NAME"
          ICON=$(echo "$BADGING" | sed -n "s/.*icon='\([^']*\)'.*/\1/p")
          ICON_FLAG=""
          if [ -n "$ICON" ] && unzip -p "$APK" "$ICON" > "/tmp/store/icon/$PKG.png" 2>/dev/null; then
            ICON_FLAG="--icon"
          else
            rm -f "/tmp/store/icon/$PKG.png"
          fi
          python3 scripts/generate-index.py \
            --store-dir /tmp/store \
            --base-url "https://raw.githubusercontent.com/${{ github.repository }}/repo" \
            --fingerprint "$FINGERPRINT" \
            --apk-version-code "$CODE" \
            --apk-version-name "$VNAME" \
            --apk-name "$APK_NAME" $ICON_FLAG
          echo "APK=$APK_NAME versionCode=$CODE versionName=$VNAME"
      - name: Publicar tienda en la rama repo
        run: |
          git config user.name "github-actions[bot]"
          git config user.email "github-actions[bot]@users.noreply.github.com"
          if git fetch origin repo 2>/dev/null; then
            git worktree add /tmp/repo-branch origin/repo
          else
            git worktree add --detach /tmp/repo-branch
            git -C /tmp/repo-branch checkout --orphan repo
            git -C /tmp/repo-branch rm -rf . >/dev/null 2>&1 || true
          fi
          cp -r /tmp/store/. /tmp/repo-branch/
          cd /tmp/repo-branch
          git add -A
          if git diff --cached --quiet; then
            echo "Sin cambios en la tienda"
          else
            git commit -m "Publicar tienda: ${{ inputs.extension }}"
            git push origin HEAD:repo
          fi
          echo "URL Mihon: https://raw.githubusercontent.com/${{ github.repository }}/repo/index.min.json"
```

## Después de publicar

- Actualizar una extensión = subir `versionCode` en su `extension.json`,
  mergear a `main` y re-correr **Publicar extensión**.
- La clave es para siempre: respaldo del `keystore-base64.txt` y de las
  contraseñas fuera de GitHub. Sin ella no hay actualizaciones firmadas
  que Mihon acepte sobre la instalación existente.
- Recientes y catálogo de Olympus siguen con parser puente (funcionan,
  probados en Mihon); cuando haya captura con esos cuerpos se cambian a
  DTO real y se sube `versionCode`.
