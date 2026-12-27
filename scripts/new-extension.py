#!/usr/bin/env python3
"""Genera una extensión nueva desde la demo, en su carpeta por idioma.

Uso:
  python3 scripts/new-extension.py --name "Mi Sitio" --lang es \
      --package misitio --base-url https://ejemplo.com

Crea extensiones/<lang>/<package>/ con su propio build.gradle.kts,
extension.json, código y pruebas, renombrando paquete, clase y baseUrl.
La extensión nueva se descubre sola en settings.gradle.kts y en CI.
"""
import argparse
import json
import pathlib
import shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent
DEMO = ROOT / "extensiones/es/demo"
OLD_PKG = "eu.kanade.tachiyomi.extension.es.demo"
OLD_PATH = "eu/kanade/tachiyomi/extension/es/demo"


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--name", required=True)
    ap.add_argument("--lang", default="es")
    ap.add_argument("--package", required=True, help="carpeta y segmento final del paquete")
    ap.add_argument("--base-url", required=True)
    ap.add_argument("--out", default=None, help="solo para pruebas: raíz alternativa")
    args = ap.parse_args()

    new_pkg = f"eu.kanade.tachiyomi.extension.{args.lang}.{args.package}"
    new_path = new_pkg.replace(".", "/")
    base = pathlib.Path(args.out).resolve() if args.out else ROOT
    out = base / "extensiones" / args.lang / args.package
    if out.exists():
        raise SystemExit(f"Ya existe: {out}")

    shutil.copytree(DEMO, out, ignore=shutil.ignore_patterns("build", ".gradle"))
    clase = f"{args.package.capitalize()}Source"
    for file in out.rglob("*"):
        if not file.is_file() or file.suffix not in {".kt", ".kts", ".xml", ".md", ".toml", ".json"}:
            continue
        text = file.read_text(encoding="utf-8")
        text = text.replace(OLD_PKG, new_pkg)
        text = text.replace("Demo (plantilla)", args.name)
        text = text.replace("DemoSource", clase)
        text = text.replace("demoFilters", f"{args.package}Filters")
        text = text.replace("DemoPreferences", f"{args.package.capitalize()}Preferences")
        text = text.replace("https://example.com", args.base_url.rstrip("/"))
        file.write_text(text, encoding="utf-8")

    meta_path = out / "extension.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    meta.update(name=args.name, lang=args.lang, package=new_pkg,
                baseUrl=args.base_url.rstrip("/"), version="1.0.0",
                versionCode=1, publish=False)
    meta_path.write_text(json.dumps(meta, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    for src_root in ("src/main/kotlin", "src/test/kotlin"):
        old_dir = out / src_root / OLD_PATH
        if old_dir.exists():
            new_dir = out / src_root / new_path
            new_dir.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(old_dir), str(new_dir))
            for f in new_dir.rglob("DemoSource.kt"):
                f.rename(f.with_name(f"{clase}.kt"))
    print(f"Extensión creada en {out}")
    print("Siguiente paso: ajusta endpoints en ApiClient.kt, DTOs y la cadena")
    print("de búsqueda (docs/BUSQUEDA.md) a la API real (HAR saneado).")


if __name__ == "__main__":
    main()
