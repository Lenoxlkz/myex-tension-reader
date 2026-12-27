#!/usr/bin/env python3
"""Genera el índice del repo de extensiones Mihon desde los extension.json.

Solo entran extensiones con "publish": true; la demo nunca se publica.

Modo legacy (solo index.min.json):
  python3 scripts/generate-index.py --out index.min.json

Modo tienda completa (lo que usa el workflow de release):
  python3 scripts/generate-index.py --store-dir /tmp/store \
      --base-url https://raw.githubusercontent.com/Lenoxlkz/myex-tension-reader/repo \
      --fingerprint <sha256-del-certificado-sin-dos-puntos> \
      --apk-version-code <versionCode real del APK> \
      --apk-version-name <versionName real del APK> \
      --apk-name tachiyomi-es.olympusscanlation-v1.6.1-release.apk [--icon]

Escribe en --store-dir:
  index.json     tienda v2 de Mihon 0.20+ (NetworkExtensionStore en JSON,
                 mismo esquema que el index.pb de keiyoushi; apkUrl absoluta)
  index.min.json legacy Tachiyomi/Mihon <=0.19; Mihon 0.20+ también lo
                 acepta si la URL termina en /index.min.json y luego lee
                 repo.json, que lo actualiza a index.json vía index_v2
  repo.json      meta con signingKeyFingerprint (obligatorio en 0.20+:
                 sin él la tienda se rechaza) e index_v2

El fingerprint es el SHA-256 del certificado de firma (clave pública):
puede vivir en el repo. La clave privada y sus contraseñas jamás.
El id de la fuente se calcula como Mihon: primeros 8 bytes del MD5 de
"<nombre en minúsculas>/<lang>/<versionId>", con el bit de signo a 0.
Ver docs/PUBLICACION.md.
"""
import argparse
import hashlib
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parent.parent
STORE_NAME = "MyEx Extensions"
STORE_SHORT_NAME = "MyEx"
WEBSITE = "https://github.com/Lenoxlkz/myex-tension-reader"


def source_id(name: str, lang: str, version_id: int = 1) -> int:
    digest = hashlib.md5(f"{name.lower()}/{lang}/{version_id}".encode()).digest()
    return int.from_bytes(digest[:8], "big") & ((1 << 63) - 1)


def _meta(meta: dict, overrides: dict) -> dict:
    meta = dict(meta)
    for key, value in overrides.items():
        if value not in (None, ""):
            meta[key] = value
    if meta.get("versionCode") is not None and "versionCode" not in overrides:
        # El versionCode propio (1, 2...) no es el del APK: Mihon
        # codifica la librería en él (1.6.2 -> 106002). Sin override
        # del APK recién compilado, se deriva del versionName.
        parts = str(meta.get("versionName", "")).split(".")
        if len(parts) == 3 and all(x.isdigit() for x in parts):
            meta["versionCode"] = int(parts[0]) * 100000 + int(parts[1]) * 1000 + int(parts[2])
    required = ("name", "lang", "package", "baseUrl", "versionCode", "versionName", "apk")
    missing = [k for k in required if meta.get(k) in (None, "")]
    if missing:
        raise SystemExit(f"{meta.get('name', '?')}: faltan campos para publicar: {missing}")
    return meta


def index_entry(meta: dict, overrides: dict | None = None) -> dict:
    meta = _meta(meta, overrides or {})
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
                "id": str(source_id(meta["name"], meta["lang"], int(meta.get("versionId", 1)))),
                "baseUrl": str(meta["baseUrl"]).rstrip("/"),
            }
        ],
    }


def store_entry(meta: dict, base_url: str, overrides: dict | None = None,
                icon: bool = False) -> dict:
    meta = _meta(meta, overrides or {})
    version_name = str(meta["versionName"])
    resources = {"apkUrl": f"{base_url}/apk/{meta['apk']}"}
    if icon:
        resources["iconUrl"] = f"{base_url}/icon/{meta['package']}.png"
    return {
        "name": meta["name"],
        "packageName": meta["package"],
        "resources": resources,
        "extensionLib": version_name.rsplit(".", 1)[0],
        "versionCode": int(meta["versionCode"]),
        "versionName": version_name,
        "contentWarning": str(meta.get("contentWarning", "SAFE")).upper(),
        "sources": [
            {
                "id": source_id(meta["name"], meta["lang"], int(meta.get("versionId", 1))),
                "name": meta["name"],
                "language": meta["lang"],
                "homeUrl": str(meta["baseUrl"]).rstrip("/"),
            }
        ],
    }


def collect_meta(root: pathlib.Path, include_unpublished: bool) -> list:
    metas = []
    for meta_path in sorted(root.glob("extensiones/*/*/extension.json")):
        meta = json.loads(meta_path.read_text(encoding="utf-8"))
        if not meta.get("publish") and not include_unpublished:
            continue
        metas.append(meta)
    return sorted(metas, key=lambda m: m.get("package", ""))


def collect(root: pathlib.Path, include_unpublished: bool) -> list:
    return [index_entry(m) for m in collect_meta(root, include_unpublished)]


def write_store(root: pathlib.Path, store_dir: pathlib.Path, base_url: str,
                fingerprint: str, overrides: dict, icon: bool = False,
                apk_package: str | None = None) -> list:
    fingerprint = fingerprint.replace(":", "").strip().lower()
    if not re.fullmatch(r"[0-9a-f]{64}", fingerprint):
        raise SystemExit("fingerprint inválido: debe ser SHA-256 hex de 64 caracteres")
    base_url = base_url.rstrip("/")
    metas = collect_meta(root, include_unpublished=False)
    if not metas:
        raise SystemExit("Sin extensiones publish:true; no se publica una tienda vacía")
    store_dir.mkdir(parents=True, exist_ok=True)
    # Los overrides describen el APK recién compilado: solo aplican a
    # su paquete, nunca a las demás extensiones ya publicadas.
    def for_meta(m: dict) -> dict:
        if apk_package and m.get("package") != apk_package:
            return {}
        return overrides

    legacy = [index_entry(m, for_meta(m)) for m in metas]
    store = {
        "name": STORE_NAME,
        "badgeLabel": STORE_SHORT_NAME,
        "signingKey": fingerprint,
        "contact": {"website": WEBSITE, "discord": None},
        "extensionListUrl": None,
        "extensionList": {
            "extensions": [
                store_entry(m, base_url, for_meta(m), icon)
                for m in metas
            ]
        },
    }
    repo = {
        "index_v2": f"{base_url}/index.json",
        "meta": {
            "name": STORE_NAME,
            "shortName": STORE_SHORT_NAME,
            "website": WEBSITE,
            "signingKeyFingerprint": fingerprint,
        },
    }
    (store_dir / "index.json").write_text(
        json.dumps(store, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (store_dir / "index.min.json").write_text(
        json.dumps(legacy, ensure_ascii=False, separators=(",", ":")) + "\n",
        encoding="utf-8")
    (store_dir / "repo.json").write_text(
        json.dumps(repo, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return legacy


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", help="modo legacy: ruta del index.min.json")
    ap.add_argument("--root", default=str(ROOT))
    ap.add_argument("--include-unpublished", action="store_true",
                    help="solo para probar el generador con la demo; no publicar así")
    ap.add_argument("--store-dir", help="modo tienda: carpeta de salida")
    ap.add_argument("--base-url", help="URL pública base de la tienda (sin barra final)")
    ap.add_argument("--fingerprint", help="SHA-256 del certificado de firma")
    ap.add_argument("--apk-version-code", type=int,
                    help="versionCode real leído del APK firmado")
    ap.add_argument("--apk-version-name", help="versionName real leído del APK firmado")
    ap.add_argument("--apk-name", help="nombre de archivo del APK publicado")
    ap.add_argument("--apk-package",
                    help="paquete del APK compilado; los overrides solo le aplican a él")
    ap.add_argument("--icon", action="store_true",
                    help="incluir iconUrl (el workflow extrae icon/<pkg>.png del APK)")
    args = ap.parse_args()
    root = pathlib.Path(args.root)
    if args.store_dir:
        if not args.base_url or not args.fingerprint:
            raise SystemExit("--store-dir exige --base-url y --fingerprint")
        overrides = {
            "versionCode": args.apk_version_code,
            "versionName": args.apk_version_name,
            "apk": args.apk_name,
        }
        entries = write_store(root, pathlib.Path(args.store_dir), args.base_url,
                              args.fingerprint, overrides, args.icon,
                              apk_package=args.apk_package)
        print(f"Tienda con {len(entries)} extensión(es) -> {args.store_dir}")
        return
    if not args.out:
        raise SystemExit("Falta --out (legacy) o --store-dir (tienda completa)")
    entries = collect(root, args.include_unpublished)
    out = pathlib.Path(args.out)
    out.write_text(json.dumps(entries, ensure_ascii=False, separators=(",", ":")) + "\n",
                   encoding="utf-8")
    print(f"{len(entries)} extensión(es) -> {out}")
    if not entries:
        print("Índice vacío: aún no hay extensión real publicable (publish: true).")


if __name__ == "__main__":
    main()
