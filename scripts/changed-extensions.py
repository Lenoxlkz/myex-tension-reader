#!/usr/bin/env python3
"""Lista extensiones cambiadas para la matriz de CI.

Uso en Actions: changed-extensions.py <base_sha> <head_sha>
Imprime JSON: [{"lang":"es","name":"demo","path":"extensiones/es/demo"}]
Si cambia algo común (scripts, workflows, gradle, docs raíz) o no hay
base válida, devuelve todas las extensiones.
"""
import json
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent


def todas():
    out = []
    base = ROOT / "extensiones"
    if base.exists():
        for lang in sorted(p for p in base.iterdir() if p.is_dir()):
            for ext in sorted(p for p in lang.iterdir() if p.is_dir()):
                if (ext / "build.gradle.kts").exists():
                    out.append({"lang": lang.name, "name": ext.name,
                                "path": f"extensiones/{lang.name}/{ext.name}"})
    return out


def main():
    exts = todas()
    if len(sys.argv) < 3 or not sys.argv[1] or set(sys.argv[1]) == {"0"}:
        print(json.dumps(exts)); return
    diff = subprocess.run(
        ["git", "diff", "--name-only", sys.argv[1], sys.argv[2]],
        cwd=ROOT, capture_output=True, text=True)
    if diff.returncode != 0:
        print(json.dumps(exts)); return
    changed = diff.stdout.splitlines()
    comunes = ("scripts/", ".github/", "gradle/", "build.gradle.kts",
               "settings.gradle.kts", "docs/", "README.md")
    if any(c.startswith(comunes) for c in changed):
        print(json.dumps(exts)); return
    tocadas = [e for e in exts if any(c.startswith(e["path"] + "/") for c in changed)]
    print(json.dumps(tocadas or exts))


if __name__ == "__main__":
    main()
