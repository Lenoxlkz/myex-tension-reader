#!/usr/bin/env python3
"""De un OpenAPI (el que genera rae-web desde un HAR saneado) a Kotlin:
DTOs @Serializable + cliente suspend con OkHttp, listos para pegar en
una extensión y mapear a los DTO de la plantilla.

Uso:
  python3 scripts/openapi-to-kotlin.py \
      --openapi cliente-openapi.json \
      --package eu.kanade.tachiyomi.extension.es.misitio \
      --out-dir extensiones/es/misitio/src/main/kotlin/eu/kanade/tachiyomi/extension/es/misitio

Genera generated/GeneratedDtos.kt y generated/GeneratedApi.kt.
Saneado: nunca copia examples/defaults del OpenAPI al código; si el
documento trae valores en securitySchemes o cabeceras Authorization/
Cookie con valor, se detiene y pide regenerar con rae-web saneado.
Tipos: string/int/long/double/boolean/array/$ref; objetos sin esquema
-> JsonElement. Lo generado es un punto de partida tipado, no la
extensión terminada: los mapeadores a SManga/SChapter/Page se escriben
contra estos DTO (ver demo).
"""
import argparse
import json
import pathlib
import re

SECRET_KEYS = {"authorization", "cookie", "x-api-key", "apikey", "access_token", "token"}


def fail(msg: str) -> "SystemExit":
    return SystemExit(f"openapi-to-kotlin: {msg}")


def check_sanitized(node, path: str = "$") -> None:
    if isinstance(node, dict):
        for key, value in node.items():
            lowered = str(key).lower()
            if lowered in SECRET_KEYS and isinstance(value, str) and value.strip() \
                    and value.strip().lower() not in {"string", "<redacted>", "redacted"}:
                raise fail(f"posible secreto en {path}.{key}: regenera el OpenAPI saneado en rae-web")
            check_sanitized(value, f"{path}.{key}")
    elif isinstance(node, list):
        for i, value in enumerate(node):
            check_sanitized(value, f"{path}[{i}]")


def pascal(name: str) -> str:
    parts = re.split(r"[^0-9A-Za-z]+", name)
    out = "".join(p[:1].upper() + p[1:] for p in parts if p)
    return out or "Generated"


def camel(name: str) -> str:
    p = pascal(name)
    return p[:1].lower() + p[1:]


def kotlin_type(schema: dict) -> str:
    if not isinstance(schema, dict):
        return "JsonElement"
    if "$ref" in schema:
        return pascal(str(schema["$ref"]).rsplit("/", 1)[-1])
    kind = schema.get("type")
    if kind == "array":
        return f"List<{kotlin_type(schema.get('items', {}))}>"
    if kind == "string":
        return "String"
    if kind == "integer":
        return "Long" if schema.get("format") == "int64" else "Int"
    if kind == "number":
        return "Double"
    if kind == "boolean":
        return "Boolean"
    return "JsonElement"


def render_dtos(package: str, schemas: dict) -> str:
    lines = [
        f"package {package}.generated",
        "",
        "import kotlinx.serialization.SerialName",
        "import kotlinx.serialization.Serializable",
        "import kotlinx.serialization.json.JsonElement",
        "",
        "/** Generado por scripts/openapi-to-kotlin.py desde OpenAPI saneado. No editar a mano. */",
        "",
    ]
    for name in sorted(schemas):
        schema = schemas[name] or {}
        props = schema.get("properties") or {}
        required = set(schema.get("required") or [])
        lines.append("@Serializable")
        lines.append(f"data class {pascal(name)}(")
        if not props:
            lines.append("    val raw: JsonElement? = null,")
        for prop in sorted(props):
            ktype = kotlin_type(props[prop])
            field = camel(prop)
            serial = f'    @SerialName("{prop}")\n' if field != prop else ""
            if prop in required:
                lines.append(f"{serial}    val {field}: {ktype},")
            else:
                default = "emptyList()" if ktype.startswith("List<") else "null"
                nullable = ktype if default == "emptyList()" else f"{ktype}?"
                lines.append(f"{serial}    val {field}: {nullable} = {default},")
        lines.append(")")
        lines.append("")
    return "\n".join(lines)


def operation_name(method: str, path: str, operation: dict) -> str:
    if operation.get("operationId"):
        return camel(str(operation["operationId"]))
    parts = [method] + [p.strip("{}") for p in path.split("/") if p and p != "api"]
    return camel("_".join(parts))


def render_api(package: str, spec: dict) -> str:
    lines = [
        f"package {package}.generated",
        "",
        "import kotlinx.serialization.json.Json",
        "import kotlinx.serialization.json.JsonElement",
        "import okhttp3.HttpUrl.Companion.toHttpUrl",
        "import okhttp3.OkHttpClient",
        "import okhttp3.Request",
        "",
        "/** Generado por scripts/openapi-to-kotlin.py. Sin credenciales: la sesión, si hace falta, la aporta la app. */",
        "class GeneratedApi(",
        "    private val baseUrl: String,",
        "    private val http: OkHttpClient = OkHttpClient(),",
        ") {",
        "    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }",
        "",
    ]
    paths = spec.get("paths") or {}
    for path in sorted(paths):
        for method in sorted(paths[path]):
            if method.lower() not in {"get", "post"}:
                continue
            operation = paths[path][method] or {}
            params = [p for p in operation.get("parameters", []) if isinstance(p, dict)]
            path_params = [p for p in params if p.get("in") == "path"]
            query_params = [p for p in params if p.get("in") == "query"]
            for placeholder in re.findall(r"\{([^}]+)\}", path):
                if placeholder not in {p.get("name") for p in path_params}:
                    path_params.append({"name": placeholder, "schema": {"type": "string"}})
            response = ((operation.get("responses") or {}).get("200") or {})
            schema = (((response.get("content") or {}).get("application/json") or {})
                      .get("schema") or {})
            return_type = kotlin_type(schema) if schema else "JsonElement"

            args = []
            for p in path_params + query_params:
                ktype = kotlin_type(p.get("schema") or {})
                if p.get("required") or p in path_params:
                    args.append(f"{camel(str(p['name']))}: {ktype}")
                else:
                    args.append(f"{camel(str(p['name']))}: {ktype}? = null")
            name = operation_name(method, path, operation)
            lines.append(f"    suspend fun {name}({', '.join(args)}): {return_type} {{")
            kotlin_path = path
            for p in path_params:
                kotlin_path = kotlin_path.replace(
                    "{" + str(p["name"]) + "}", "${" + camel(str(p["name"])) + "}")
            lines.append(f'        val url = (baseUrl.trimEnd(\'/\') + "{kotlin_path}").toHttpUrl()')
            lines.append("            .newBuilder()")
            for p in query_params:
                field = camel(str(p["name"]))
                if p.get("required"):
                    lines.append(f'            .addQueryParameter("{p["name"]}", {field}.toString())')
                else:
                    lines.append(
                        f'            .apply {{ {field}?.let {{ addQueryParameter("{p["name"]}", it.toString()) }} }}')
            lines.append("            .build()")
            lines.append('        val request = Request.Builder().url(url).header("Accept", "application/json").build()')
            lines.append("        val body = http.newCall(request).execute().use { response ->")
            lines.append('            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }')
            lines.append('            response.body?.string().orEmpty()')
            lines.append("        }")
            lines.append(f"        return json.decodeFromString(body)")
            lines.append("    }")
            lines.append("")
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--openapi", required=True)
    ap.add_argument("--package", required=True)
    ap.add_argument("--out-dir", required=True,
                    help="raíz Kotlin de la extensión; se crea generated/ dentro")
    args = ap.parse_args()

    spec = json.loads(pathlib.Path(args.openapi).read_text(encoding="utf-8"))
    if not str(spec.get("openapi", "")).startswith("3"):
        raise fail("se esperaba un documento OpenAPI 3.x")
    check_sanitized(spec)

    schemas = ((spec.get("components") or {}).get("schemas") or {})
    out = pathlib.Path(args.out_dir) / "generated"
    out.mkdir(parents=True, exist_ok=True)
    (out / "GeneratedDtos.kt").write_text(render_dtos(args.package, schemas), encoding="utf-8")
    (out / "GeneratedApi.kt").write_text(render_api(args.package, spec), encoding="utf-8")
    print(f"DTOs: {len(schemas)} esquemas -> {out / 'GeneratedDtos.kt'}")
    print(f"Cliente: {out / 'GeneratedApi.kt'}")


if __name__ == "__main__":
    main()
