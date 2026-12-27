#!/usr/bin/env python3
"""Sincroniza una extensión de este repo dentro de un checkout de
keiyoushi/extensions-source para compilarla con su build real (KeiSource,
KSP @Source, plugin de extensión y APK).

Uso:
  python3 scripts/sync-keiyoushi.py \
      --extension extensiones/es/demo \
      --keiyoushi-dir /ruta/a/extensions-source

Transformación (determinista, sin red):
- Lee extension.json (nombre, idioma, baseUrl, versionCode, contentWarning).
- Copia src/main/kotlin/** a <keiyoushi>/src/<lang>/<carpeta>/src/**
  (el plugin de keiyoushi rewirea el source set al `src/` del módulo).
- Copia src/main/res/** a .../res/** si existe.
- Genera build.gradle.kts con el DSL vigente:
    plugins { alias(kei.plugins.extension) }
    keiyoushi { name; versionCode; contentWarning; pkgName; source { name; lang; baseUrl; versionId } }
- NO copia AndroidManifest.xml (lo genera el build de keiyoushi),
  ni tests, ni fixtures, ni extension.json.
- Rechaza si encuentra un .har o patrones de cookie/token en el código.

El checkout de keiyoushi debe estar en el commit fijado en
docs/COMPILACION.md (KEIYOUSHI_PIN). Este script no clona nada: en CI el
workflow hace checkout del repo fijado y luego llama aquí.
"""
import argparse
import json
import pathlib
import re
import shutil
import sys

SECRET_RE = re.compile(
    r"(Cookie:\s*\S|Authorization:\s*(Bearer|Basic)\s*\S|cf_clearance=\S|sessionid=\S)"
)
CONTENT_WARNINGS = {"SAFE", "MIXED", "NSFW"}


def fail(msg: str) -> "SystemExit":
    return SystemExit(f"sync-keiyoushi: {msg}")


def kotlin_string(value: str) -> str:
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def render_build_gradle(meta: dict) -> str:
    warning = str(meta.get("contentWarning", "NSFW" if meta.get("nsfw") else "SAFE")).upper()
    if warning not in CONTENT_WARNINGS:
        raise fail(f"contentWarning inválido: {warning!r} (SAFE|MIXED|NSFW)")
    version_code = int(meta.get("versionCode", 1))
    if version_code < 0:
        raise fail("versionCode debe ser >= 0")
    name = kotlin_string(str(meta["name"]))
    version_id = int(meta.get("versionId", 1))
    if version_id < 1:
        raise fail("versionId debe ser >= 1")
    pkg = str(meta.get("package", ""))
    pkg_suffix = pkg.removeprefix("eu.kanade.tachiyomi.extension.")
    pkg_line = f"    pkgName = {kotlin_string(pkg_suffix)}\n" if pkg_suffix and pkg_suffix != pkg else ""
    lang = kotlin_string(str(meta["lang"]))
    base_url = kotlin_string(str(meta["baseUrl"]).rstrip("/"))
    return f"""import io.github.keiyoushi.gradle.api.ContentWarning

plugins {{
    alias(kei.plugins.extension)
}}

keiyoushi {{
    name = {name}
    versionCode = {version_code}
    contentWarning = ContentWarning.{warning}
{pkg_line}    source {{
        name = {name}
        lang = {lang}
        baseUrl = {base_url}
        versionId = {version_id}
    }}
}}
"""


def sync(extension_dir: pathlib.Path, keiyoushi_dir: pathlib.Path) -> pathlib.Path:
    meta_path = extension_dir / "extension.json"
    if not meta_path.exists():
        raise fail(f"falta {meta_path}")
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    for key in ("name", "lang", "baseUrl"):
        if not meta.get(key):
            raise fail(f"extension.json sin {key!r}")

    kotlin_root = extension_dir / "src/main/kotlin"
    if not kotlin_root.is_dir():
        raise fail(f"falta {kotlin_root}")

    sources = sorted(kotlin_root.rglob("*.kt"))
    if not sources:
        raise fail("sin fuentes Kotlin")
    for f in extension_dir.rglob("*"):
        if f.is_file() and f.suffix.lower() == ".har":
            raise fail(f"HAR en la extensión: {f} (se sanea y nunca se sube)")
    for f in sources:
        if SECRET_RE.search(f.read_text(encoding="utf-8")):
            raise fail(f"posible cookie/token en {f}: se ignora, no se usa, se limpia")

    dest = keiyoushi_dir / "src" / str(meta["lang"]) / extension_dir.name
    if dest.exists():
        shutil.rmtree(dest)
    (dest / "src").mkdir(parents=True)

    for f in sources:
        target = dest / "src" / f.relative_to(kotlin_root)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(f, target)

    res_root = extension_dir / "src/main/res"
    if res_root.is_dir():
        shutil.copytree(res_root, dest / "res")

    (dest / "build.gradle.kts").write_text(render_build_gradle(meta), encoding="utf-8")
    return dest


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--extension", required=True, help="p. ej. extensiones/es/demo")
    ap.add_argument("--keiyoushi-dir", required=True, help="checkout de keiyoushi/extensions-source")
    args = ap.parse_args()

    extension_dir = pathlib.Path(args.extension)
    keiyoushi_dir = pathlib.Path(args.keiyoushi_dir)
    if not (keiyoushi_dir / "settings.gradle.kts").exists():
        raise fail(f"{keiyoushi_dir} no parece un checkout de extensions-source")

    dest = sync(extension_dir, keiyoushi_dir)
    meta = json.loads((extension_dir / "extension.json").read_text(encoding="utf-8"))
    module = f":src:{meta['lang']}:{extension_dir.name}"
    print(f"Sincronizada en {dest}")
    print(f"Módulo Gradle: {module}")
    print(f"Compilar: (cd {keiyoushi_dir} && ./gradlew {module}:assembleRelease)")


if __name__ == "__main__":
    main()
