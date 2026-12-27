#!/usr/bin/env python3
"""Genera index.min.json (formato legacy Tachiyomi/Mihon) desde los
extension.json del repo. Solo entran extensiones con "publish": true;
la demo (publish: false) nunca se publica como extensión real.

Uso:
  python3 scripts/generate-index.py --out index.min.json
  python3 scripts/generate-index.py --out /tmp/index.json --include-unpublished

Cada extensión publicable debe declarar en extension.json:
  name, lang, package, baseUrl, versionCode (int), versionName ("1.7.1"),
  apk ("tachiyomi-es.misitio-v1.7.1-release.apk"), nsfw o contentWarning.
El id de la fuente se calcula como Mihon: primeros 8 bytes del MD5 de
"<nombre en minúsculas>/<lang>/1", con el bit de signo a 0.

Nota: Mihon 0.20+ además lee repo.json junto al index.min.json y exige
signingKeyFingerprint de la clave que firma los APK. Eso depende de la
clave de firma de Abraham; ver docs/COMPILACION.md. Este generador deja
listo el índice legacy y valida los metadatos antes de publicar.
"""
import argparse
import hashlib
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent


def source_id(name: str, lang: str, version_id: int = 1) -> int:
    digest = hashlib.md5(f"{name.lower()}/{lang}/{version_id}".encode()).digest()
    return int.from_bytes(digest[:8], "big") & ((1 << 63) - 1)


def index_entry(meta: dict) -> dict:
    required = ("name", "lang", "package", "baseUrl", "versionCode", "versionName", "apk")
    missing = [k for k in required if meta.get(k) in (None, "")]
    if missing:
        raise SystemExit(f"{meta.get('name', '?')}: faltan campos para publicar: {missing}")
    nsfw = 1 if (meta.get("nsfw") or str(meta.get("contentWarning", "")).upper() == "NSFW") else 0
    return {
        "name": f"Tachiyomi: {meta['name']}",
        "pkg": meta["package"],
        "apk": meta["apk"],
        "lang": meta["lang"],
        "code": int(meta["versionCode"]),
        "version": str(meta["versionName"]),
        "nsfw": nsfw,
        "sources": [
            {
                "name": meta["name"],
                "lang": meta["lang"],
                "id": str(source_id(meta["name"], meta["lang"])),
                "baseUrl": str(meta["baseUrl"]).rstrip("/"),
            }
        ],
    }


def collect(root: pathlib.Path, include_unpublished: bool) -> list:
    entries = []
    for meta_path in sorted(root.glob("extensiones/*/*/extension.json")):
        meta = json.loads(meta_path.read_text(encoding="utf-8"))
        if not meta.get("publish") and not include_unpublished:
            continue
        entries.append(index_entry(meta))
    return sorted(entries, key=lambda e: e["pkg"])


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", required=True)
    ap.add_argument("--root", default=str(ROOT))
    ap.add_argument("--include-unpublished", action="store_true",
                    help="solo para probar el generador con la demo; no publicar así")
    args = ap.parse_args()

    entries = collect(pathlib.Path(args.root), args.include_unpublished)
    out = pathlib.Path(args.out)
    out.write_text(json.dumps(entries, ensure_ascii=False, separators=(",", ":")) + "\n",
                   encoding="utf-8")
    print(f"{len(entries)} extensión(es) -> {out}")
    if not entries:
        print("Índice vacío: aún no hay extensión real publicable (publish: true).")


if __name__ == "__main__":
    main()
