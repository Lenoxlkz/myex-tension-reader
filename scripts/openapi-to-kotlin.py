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
Tipos: string/int/long/double/boolean/array/$ref; objetos anidados con
propiedades -> DTO anidado propio (ParentProp); nullable se respeta;
objetos sin esquema -> JsonElement. POST con requestBody JSON envia el
DTO de peticion serializado (antes se generaba como GET sin cuerpo);
respuesta sin esquema -> cuerpo crudo String; 204 -> Unit. Lo generado
nace en formato ktlint de keiyoushi (indent 4, trailing commas, imports
ordenados y solo los usados, lineas <=140): spotless no debe tocarlo. Lo generado es un punto de partida tipado, no la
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



def _is_object_schema(schema) -> bool:
    return isinstance(schema, dict) and (schema.get("type") == "object" or "properties" in schema)


def kotlin_type(schema: dict, nested_name: str = "Nested", registry: dict | None = None) -> str:
    """Tipo Kotlin de un esquema. Los objetos anidados con propiedades se
    registran en `registry` (nombre -> esquema) para emitir su DTO."""
    if not isinstance(schema, dict):
        return "JsonElement"
    if "$ref" in schema:
        base = pascal(str(schema["$ref"]).rsplit("/", 1)[-1])
    else:
        kind = schema.get("type")
        if kind == "array":
            base = f"List<{kotlin_type(schema.get('items', {}), nested_name + 'Item', registry)}>"
        elif kind == "string":
            base = "String"
        elif kind == "integer":
            base = "Long" if schema.get("format") == "int64" else "Int"
        elif kind == "number":
            base = "Double"
        elif kind == "boolean":
            base = "Boolean"
        elif _is_object_schema(schema) and schema.get("properties"):
            if registry is not None:
                registry.setdefault(nested_name, schema)
            base = nested_name
        else:
            base = "JsonElement"
    if schema.get("nullable") and not base.endswith("?"):
        base += "?"
    return base


def _render_dto(name: str, schema: dict, registry: dict) -> list:
    props = schema.get("properties") or {}
    required = set(schema.get("required") or [])
    lines = ["@Serializable", f"data class {pascal(name)}("]
    if not props:
        lines.append("    val raw: JsonElement? = null,")
    for prop in sorted(props):
        prop_schema = props[prop] or {}
        ktype = kotlin_type(prop_schema, pascal(name) + pascal(prop), registry)
        field = camel(prop)
        if field != prop:
            lines.append(f'    @SerialName("{prop}")')
        if prop in required and not prop_schema.get("nullable"):
            lines.append(f"    val {field}: {ktype},")
        elif ktype.startswith("List<"):
            lines.append(f"    val {field}: {ktype} = emptyList(),")
        else:
            nullable = ktype if ktype.endswith("?") else f"{ktype}?"
            lines.append(f"    val {field}: {nullable} = null,")
    lines.append(")")
    return lines


def render_dtos(package: str, schemas: dict) -> str:
    registry: dict = {}
    blocks = []
    for name in sorted(schemas):
        blocks.append(_render_dto(name, schemas[name] or {}, registry))
    # DTOs anidados descubiertos al renderizar (pueden descubrir mas).
    rendered = {pascal(n) for n in schemas}
    while True:
        pending = [n for n in sorted(registry) if n not in rendered]
        if not pending:
            break
        for name in pending:
            rendered.add(name)
            blocks.append(_render_dto(name, registry[name], registry))
    body_text = "\n\n".join("\n".join(b) for b in blocks)
    imports = ["import kotlinx.serialization.Serializable"]
    if "@SerialName" in body_text:
        imports.insert(0, "import kotlinx.serialization.SerialName")
    if "JsonElement" in body_text:
        imports.append("import kotlinx.serialization.json.JsonElement")
    lines = [f"package {package}.generated", ""] + sorted(imports) + [
        "",
        "/** Generado por scripts/openapi-to-kotlin.py desde OpenAPI saneado. No editar a mano. */",
        "",
        body_text,
        "",
    ]
    return "\n".join(lines)


def operation_name(method: str, path: str, operation: dict) -> str:
    if operation.get("operationId"):
        return camel(str(operation["operationId"]))
    parts = [method] + [p.strip("{}") for p in path.split("/") if p and p != "api"]
    return camel("_".join(parts))


def _response_schema(operation: dict):
    """(codigo, esquema|None) de la respuesta de exito preferida."""
    responses = operation.get("responses") or {}
    for code in ("200", "201", "204"):
        if code in responses:
            schema = (((responses[code] or {}).get("content") or {})
                      .get("application/json") or {}).get("schema")
            return code, schema
    return None, None


def render_api(package: str, spec: dict) -> str:
    methods = []
    uses_json = False
    uses_body = False
    paths = spec.get("paths") or {}
    for path in sorted(paths):
        for method in sorted(paths[path]):
            if method.lower() not in {"get", "post", "put", "patch", "delete"}:
                continue
            operation = paths[path][method] or {}
            params = [p for p in operation.get("parameters", []) if isinstance(p, dict)]
            path_params = [p for p in params if p.get("in") == "path"]
            query_params = [p for p in params if p.get("in") == "query"]
            for placeholder in re.findall(r"\{([^}]+)\}", path):
                if placeholder not in {p.get("name") for p in path_params}:
                    path_params.append({"name": placeholder, "schema": {"type": "string"}})
            code, schema = _response_schema(operation)
            if code == "204" or (schema is None and method.lower() != "get" and code is None):
                return_type = "Unit"
            elif schema:
                return_type = kotlin_type(schema)
                if return_type != "String":
                    uses_json = True
            else:
                # Sin esquema de respuesta capturado: cuerpo crudo, el
                # adaptador parsea (puente documentado, no se inventa DTO).
                return_type = "String"
            request_schema = ((((operation.get("requestBody") or {}).get("content") or {})
                               .get("application/json") or {}).get("schema"))
            args = []
            for p in path_params + query_params:
                ktype = kotlin_type(p.get("schema") or {})
                if p.get("required") or p in path_params:
                    args.append(f"{camel(str(p['name']))}: {ktype}")
                else:
                    args.append(f"{camel(str(p['name']))}: {ktype}? = null")
            if request_schema:
                args.append(f"body: {kotlin_type(request_schema)}")
                uses_json = True
                uses_body = True
            name = operation_name(method, path, operation)
            kotlin_path = path
            for p in path_params:
                kotlin_path = kotlin_path.replace(
                    "{" + str(p["name"]) + "}", "$" + camel(str(p["name"])))
            lines = []
            suffix = "" if return_type == "Unit" else f": {return_type}"
            signature = f"    suspend fun {name}({', '.join(args)}){suffix}"
            if len(args) <= 1 and len(signature) <= 140:
                lines.append(signature + " {")
            else:
                lines.append(f"    suspend fun {name}(")
                lines += [f"        {arg}," for arg in args]
                lines.append(f"    ){suffix} {{")
            lines.append("        val url =")
            lines.append(f'            (baseUrl.trimEnd(\'/\') + "{kotlin_path}")')
            lines.append("                .toHttpUrl()")
            lines.append("                .newBuilder()")
            for p in query_params:
                field = camel(str(p["name"]))
                if p.get("required"):
                    lines.append(f'                .addQueryParameter("{p["name"]}", {field}.toString())')
                else:
                    lines.append(
                        f'                .apply {{ {field}?.let {{ addQueryParameter("{p["name"]}", it.toString()) }} }}')
            lines.append("                .build()")
            lines.append("        val request =")
            lines.append("            Request")
            lines.append("                .Builder()")
            lines.append("                .url(url)")
            lines.append('                .header("Accept", "application/json")')
            if method.lower() != "get":
                if request_schema:
                    lines.append(
                        f"                .{method.lower()}(json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE))")
                else:
                    lines.append(f"                .{method.lower()}(ByteArray(0).toRequestBody())")
                    uses_body = True
            lines.append("                .build()")
            lines.append("        val responseBody =")
            lines.append("            http.newCall(request).execute().use { response ->")
            lines.append('                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }')
            lines.append("                response.body?.string().orEmpty()")
            lines.append("            }")
            if return_type == "Unit":
                lines.append("        // 204/sin cuerpo: nada que decodificar.")
            elif return_type == "String":
                lines.append("        return responseBody")
            else:
                lines.append("        return json.decodeFromString(responseBody)")
            lines.append("    }")
            methods.append(lines)
    imports = [
        "import okhttp3.HttpUrl.Companion.toHttpUrl",
        "import okhttp3.OkHttpClient",
        "import okhttp3.Request",
    ]
    if uses_json:
        imports.append("import kotlinx.serialization.json.Json")
    if uses_body:
        imports.append("import kotlinx.serialization.encodeToString")
    if uses_body:
        imports.append("import okhttp3.MediaType.Companion.toMediaType")
        imports.append("import okhttp3.RequestBody.Companion.toRequestBody")
    lines = [f"package {package}.generated", ""] + sorted(imports) + [
        "",
        "/**",
        " * Generado por scripts/openapi-to-kotlin.py. Sin credenciales: la",
        " * sesión, si hace falta, la aporta la app. No editar a mano.",
        " */",
        "class GeneratedApi(",
        "    private val baseUrl: String,",
        "    private val http: OkHttpClient = OkHttpClient(),",
        ") {",
    ]
    if uses_json:
        lines.append("    private val json =")
        lines.append("        Json {")
        lines.append("            ignoreUnknownKeys = true")
        lines.append("            coerceInputValues = true")
        lines.append("        }")
        lines.append("")
    for i, method_lines in enumerate(methods):
        if i:
            lines.append("")
        lines += method_lines
    if uses_body:
        lines += [
            "",
            "    private companion object {",
            '        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()',
            "    }",
        ]
    lines += ["}", ""]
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
