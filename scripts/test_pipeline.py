#!/usr/bin/env python3
"""Pruebas del pipeline HAR->extensión con fixtures sintéticos saneados.
Sin red, sin datos reales, sin secretos. Ejecutar:
  python3 scripts/test_pipeline.py
"""
import importlib.util
import json
import pathlib
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent


def load(name: str):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


sync = load("sync-keiyoushi")
index = load("generate-index")
openapi = load("openapi-to-kotlin")

OPENAPI_FIXTURE = {
    "openapi": "3.1.0",
    "info": {"title": "Sitio ficticio", "version": "1"},
    "paths": {
        "/api/popular": {"get": {
            "operationId": "getPopular",
            "parameters": [{"name": "page", "in": "query", "required": True,
                            "schema": {"type": "integer"}}],
            "responses": {"200": {"content": {"application/json": {
                "schema": {"$ref": "#/components/schemas/PagedManga"}}}}},
        }},
        "/api/manga/{slug}/chapters": {"get": {
            "operationId": "getChapters",
            "parameters": [{"name": "slug", "in": "path", "required": True,
                            "schema": {"type": "string"}}],
            "responses": {"200": {"content": {"application/json": {
                "schema": {"type": "array",
                           "items": {"$ref": "#/components/schemas/Chapter"}}}}}},
        }},
    },
    "components": {"schemas": {
        "PagedManga": {"type": "object", "required": ["items"], "properties": {
            "items": {"type": "array", "items": {"$ref": "#/components/schemas/MangaSummary"}},
            "has_next": {"type": "boolean"},
        }},
        "MangaSummary": {"type": "object", "required": ["id", "title"], "properties": {
            "id": {"type": "string"}, "title": {"type": "string"},
            "cover_url": {"type": "string"},
        }},
        "Chapter": {"type": "object", "required": ["id"], "properties": {
            "id": {"type": "string"}, "number": {"type": "number"},
        }},
    }},
}


class PipelineTest(unittest.TestCase):
    def test_sync_transforma_a_layout_keiyoushi(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp = pathlib.Path(tmp)
            ext = tmp / "extensiones/es/demo"
            src = ext / "src/main/kotlin/eu/kanade/tachiyomi/extension/es/demo"
            src.mkdir(parents=True)
            (src / "DemoSource.kt").write_text("package demo\n", encoding="utf-8")
            (ext / "extension.json").write_text(json.dumps({
                "name": "Demo", "lang": "es", "baseUrl": "https://example.com/",
                "versionCode": 1, "contentWarning": "SAFE",
            }), encoding="utf-8")
            kei = tmp / "extensions-source"
            kei.mkdir()
            (kei / "settings.gradle.kts").write_text("", encoding="utf-8")

            dest = sync.sync(ext, kei)
            self.assertTrue((dest / "src/eu/kanade/tachiyomi/extension/es/demo/DemoSource.kt").exists())
            gradle = (dest / "build.gradle.kts").read_text(encoding="utf-8")
            self.assertIn("alias(kei.plugins.extension)", gradle)
            self.assertIn('baseUrl = "https://example.com"', gradle)
            self.assertIn("ContentWarning.SAFE", gradle)

    def test_sync_rechaza_har(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp = pathlib.Path(tmp)
            ext = tmp / "ext"
            (ext / "src/main/kotlin").mkdir(parents=True)
            (ext / "src/main/kotlin/A.kt").write_text("class A\n", encoding="utf-8")
            (ext / "captura.har").write_text("{}", encoding="utf-8")
            (ext / "extension.json").write_text(json.dumps(
                {"name": "X", "lang": "es", "baseUrl": "https://example.com"}), encoding="utf-8")
            with self.assertRaises(SystemExit):
                sync.sync(ext, tmp)

    def test_openapi_genera_dtos_y_cliente(self):
        dtos = openapi.render_dtos("eu.kanade.tachiyomi.extension.es.demo",
                                   OPENAPI_FIXTURE["components"]["schemas"])
        self.assertIn("data class PagedManga(", dtos)
        self.assertIn('@SerialName("has_next")', dtos)
        self.assertIn("val items: List<MangaSummary>,", dtos)
        api = openapi.render_api("eu.kanade.tachiyomi.extension.es.demo", OPENAPI_FIXTURE)
        self.assertIn("suspend fun getPopular(page: Int): PagedManga", api)
        self.assertIn("suspend fun getChapters(slug: String): List<Chapter>", api)
        self.assertNotIn("Authorization", api)

    def test_openapi_post_con_cuerpo_y_respuestas(self):
        spec = {
            "openapi": "3.0.3",
            "info": {"title": "Ficticio", "version": "1"},
            "paths": {
                "/api/read": {"post": {
                    "operationId": "postRead",
                    "requestBody": {"content": {"application/json": {
                        "schema": {"$ref": "#/components/schemas/ReadRequest"}}}},
                    "responses": {"200": {"content": {"application/json": {
                        "schema": {"$ref": "#/components/schemas/ReadResponse"}}}}},
                }},
                "/api/track": {"post": {
                    "operationId": "postTrack",
                    "requestBody": {"content": {"application/json": {
                        "schema": {"$ref": "#/components/schemas/ReadRequest"}}}},
                    "responses": {"204": {}},
                }},
                "/api/sin-esquema": {"get": {
                    "operationId": "getSinEsquema",
                    "responses": {"200": {}},
                }},
            },
            "components": {"schemas": {
                "ReadRequest": {"type": "object", "required": ["chapter_id"],
                                "properties": {"chapter_id": {"type": "integer"}}},
                "ReadResponse": {"type": "object", "required": ["data", "meta"],
                                 "properties": {
                                     "data": {"type": "array", "items": {
                                         "type": "object", "required": ["id", "team"],
                                         "properties": {
                                             "id": {"type": "integer"},
                                             "team": {"type": "object", "nullable": True,
                                                      "required": ["name"],
                                                      "properties": {
                                                          "name": {"type": "string"}}}}}},
                                     "meta": {"type": "object", "required": ["last_page"],
                                              "properties": {
                                                  "last_page": {"type": "integer"}}}}},
            }},
        }
        api = openapi.render_api("eu.kanade.tachiyomi.extension.es.demo", spec)
        # POST lleva cuerpo serializado, no se genera como GET.
        self.assertIn("suspend fun postRead(body: ReadRequest): ReadResponse", api)
        self.assertIn(".post(json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE))", api)
        self.assertIn("suspend fun postTrack(body: ReadRequest) {", api)
        # Sin esquema: cuerpo crudo String, sin decodeFromString<String>.
        self.assertIn("suspend fun getSinEsquema(): String", api)
        self.assertIn("return responseBody", api)
        dtos = openapi.render_dtos("eu.kanade.tachiyomi.extension.es.demo",
                                   spec["components"]["schemas"])
        # Objetos anidados -> DTO propio; nullable respetado.
        self.assertIn("data class ReadResponseDataItem(", dtos)
        self.assertIn("val team: ReadResponseDataItemTeam? = null,", dtos)
        self.assertIn("data class ReadResponseMeta(", dtos)
        for text in (api, dtos):
            self.assertTrue(all(len(line) <= 140 for line in text.splitlines()))
            self.assertNotIn("\t", text)
            self.assertTrue(text.endswith("\n") and not text.endswith("\n\n"))

    def test_openapi_rechaza_secreto(self):
        bad = {"openapi": "3.1.0", "paths": {}, "components": {"securitySchemes": {
            "bearer": {"type": "http", "scheme": "bearer", "authorization": "Bearer abc123"}}}}
        with self.assertRaises(SystemExit):
            openapi.check_sanitized(bad)

    def test_indice_excluye_demo_y_calcula_id(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            demo = root / "extensiones/es/demo"
            demo.mkdir(parents=True)
            (demo / "extension.json").write_text(json.dumps({
                "name": "Demo", "lang": "es", "publish": False,
                "package": "eu.kanade.tachiyomi.extension.es.demo",
                "baseUrl": "https://example.com", "versionCode": 1,
                "versionName": "1.7.1", "apk": "demo.apk",
            }), encoding="utf-8")
            self.assertEqual(index.collect(root, include_unpublished=False), [])
            entries = index.collect(root, include_unpublished=True)
            self.assertEqual(len(entries), 1)
            self.assertEqual(entries[0]["name"], "Tachiyomi: Demo")
            self.assertEqual(entries[0]["sources"][0]["id"],
                             str(index.source_id("Demo", "es")))

    def test_tienda_v2_repo_y_legacy(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            ext = root / "extensiones/es/olympus"
            ext.mkdir(parents=True)
            (ext / "extension.json").write_text(json.dumps({
                "name": "Olympus", "lang": "es", "publish": True,
                "package": "eu.kanade.tachiyomi.extension.es.olympus",
                "baseUrl": "https://example.com", "versionCode": 2,
                "versionName": "1.6.2", "contentWarning": "MIXED",
                "apk": "tachiyomi-es.olympus-v1.6.2-release.apk",
            }), encoding="utf-8")
            store = root / "store"
            index.write_store(root, store, "https://example.com/repo", "a" * 64,
                              {"versionCode": 106002}, icon=True)
            v2 = json.loads((store / "index.json").read_text(encoding="utf-8"))
            entry = v2["extensionList"]["extensions"][0]
            self.assertEqual(v2["signingKey"], "a" * 64)
            self.assertEqual(entry["versionCode"], 106002)
            self.assertEqual(entry["extensionLib"], "1.6")
            self.assertTrue(entry["resources"]["apkUrl"].endswith("/apk/" + entry["resources"]["apkUrl"].rsplit("/", 1)[1]))
            repo = json.loads((store / "repo.json").read_text(encoding="utf-8"))
            self.assertEqual(repo["meta"]["signingKeyFingerprint"], "a" * 64)
            self.assertEqual(repo["index_v2"], "https://example.com/repo/index.json")
            legacy = json.loads((store / "index.min.json").read_text(encoding="utf-8"))
            self.assertEqual(legacy[0]["code"], 106002)

    def test_tienda_overrides_solo_para_el_paquete_publicado(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            for folder, name, pkg, version in (
                ("olympus", "Olympus", "eu.kanade.tachiyomi.extension.es.olympus", "1.6.2"),
                ("manhwaweb", "ManhwaWeb", "eu.kanade.tachiyomi.extension.es.manhwaweb", "1.6.1"),
            ):
                ext = root / "extensiones/es" / folder
                ext.mkdir(parents=True)
                (ext / "extension.json").write_text(json.dumps({
                    "name": name, "lang": "es", "publish": True, "package": pkg,
                    "baseUrl": "https://example.com", "versionCode": 1,
                    "versionName": version, "contentWarning": "MIXED",
                    "apk": f"tachiyomi-es.{folder}-v{version}-release.apk",
                }), encoding="utf-8")
            store = root / "store"
            index.write_store(
                root, store, "https://example.com/repo", "a" * 64,
                {"versionCode": 106001, "versionName": "1.6.1",
                 "apk": "tachiyomi-es.manhwaweb-v1.6.1-release.apk"},
                apk_package="eu.kanade.tachiyomi.extension.es.manhwaweb",
            )
            legacy = json.loads((store / "index.min.json").read_text(encoding="utf-8"))
            by_pkg = {e["pkg"]: e for e in legacy}
            self.assertEqual(by_pkg["eu.kanade.tachiyomi.extension.es.manhwaweb"]["code"], 106001)
            olympus = by_pkg["eu.kanade.tachiyomi.extension.es.olympus"]
            self.assertEqual(olympus["code"], 106002)
            self.assertEqual(olympus["apk"], "tachiyomi-es.olympus-v1.6.2-release.apk")


if __name__ == "__main__":
    unittest.main(verbosity=2)
