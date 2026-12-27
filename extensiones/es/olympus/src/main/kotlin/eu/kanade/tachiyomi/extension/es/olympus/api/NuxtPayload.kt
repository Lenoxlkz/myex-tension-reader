package eu.kanade.tachiyomi.extension.es.olympus.api

import eu.kanade.tachiyomi.extension.es.olympus.dto.OlympusReaderPayloadDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.OlympusSeriesPayloadDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull

/**
 * Parser del payload SSR de Nuxt (`__NUXT_DATA__`, formato devalue)
 * de detalle y lector. Olympus no expone detalle ni páginas por API:
 * viven en el HTML de `/series/{type}-{slug}` y
 * `/series/{type}-{slug}/capitulo/{name}` (HAR v2 con cuerpos).
 *
 * Acepta las dos formas: el devalue crudo del HTML (array plano donde
 * los valores son índices a otros elementos, con marcadores tipo
 * `ShallowReactive`) y el payload ya resuelto a objetos (fixtures
 * saneadas del análisis). Si no encuentra la rama esperada, falla en
 * voz alta con [ApiException.Parse], nunca devuelve vacío silencioso.
 */
object NuxtPayload {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    private val scriptRegex =
        Regex(
            """<script[^>]*id="__NUXT_DATA__"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
    private val wrappers = setOf("ShallowReactive", "Reactive", "Ref", "ShallowRef", "Readonly")

    /** Detalle de serie desde el HTML SSR (o JSON de payload resuelto). */
    fun seriesDetail(htmlOrJson: String): OlympusSeriesPayloadDto {
        val root = payloadRoot(htmlOrJson)
        val node =
            findObject(root) { obj ->
                val data = obj["data"] as? JsonObject
                data != null && data["slug"] != null && (data["summary"] != null || data["genres"] != null)
            } ?: throw ApiException.Parse(IllegalStateException("payload sin detalle de serie"))
        return decode(node["data"] ?: node)
    }

    /** Lector (páginas) desde el HTML SSR (o JSON de payload resuelto). */
    fun reader(htmlOrJson: String): OlympusReaderPayloadDto {
        val root = payloadRoot(htmlOrJson)
        val node =
            findObject(root) { obj ->
                (obj["chapter"] as? JsonObject)?.get("pages") is JsonArray
            } ?: throw ApiException.Parse(IllegalStateException("payload sin lector/páginas"))
        return decode(node)
    }

    private inline fun <reified T> decode(element: JsonElement): T = try {
        json.decodeFromJsonElement<T>(element)
    } catch (e: Exception) {
        throw ApiException.Parse(e)
    }

    private fun payloadRoot(htmlOrJson: String): JsonElement {
        val text =
            scriptRegex
                .find(htmlOrJson)
                ?.groupValues
                ?.get(1)
                ?.trim()
                ?: htmlOrJson.trim()
        val parsed =
            try {
                json.parseToJsonElement(text)
            } catch (e: Exception) {
                throw ApiException.Parse(e)
            }
        return if (parsed is JsonArray) unflatten(parsed) else parsed
    }

    /**
     * Devalue: array plano; objetos/arrays guardan índices (enteros) a
     * otros elementos del array raíz. Marcadores de reactividad de
     * Nuxt (`["ShallowReactive", indice]`) se desenvuelven. Índices
     * negativos son especiales en devalue (-1 = undefined). Ciclos se
     * cortan con null para no colgar el parser.
     */
    private fun unflatten(root: JsonArray): JsonElement = Devalue(root, wrappers).resolve(0, emptySet())

    private class Devalue(
        private val root: JsonArray,
        private val wrappers: Set<String>,
    ) {
        fun resolve(
            index: Int,
            seen: Set<Int>,
        ): JsonElement {
            if (index < 0 || index >= root.size || index in seen) return JsonNull
            return when (val value = root[index]) {
                is JsonObject -> {
                    buildJsonObject {
                        for ((key, ref) in value) {
                            put(key, resolveRef(ref, seen + index))
                        }
                    }
                }
                is JsonArray -> {
                    val marker = (value.firstOrNull() as? JsonPrimitive)?.contentOrNull
                    when {
                        marker in wrappers && value.size >= 2 -> {
                            resolveRef(value[1], seen + index)
                        }
                        marker == "Date" && value.size >= 2 -> {
                            value[1]
                        }
                        else -> {
                            buildJsonArray {
                                for (ref in value) {
                                    add(resolveRef(ref, seen + index))
                                }
                            }
                        }
                    }
                }
                else -> {
                    value
                }
            }
        }

        private fun resolveRef(
            ref: JsonElement,
            seen: Set<Int>,
        ): JsonElement {
            val primitive = ref as? JsonPrimitive
            val index = if (primitive != null && !primitive.isString) primitive.intOrNull else null
            return if (index != null) resolve(index, seen) else ref
        }
    }

    private fun findObject(
        node: JsonElement,
        depth: Int = 0,
        match: (JsonObject) -> Boolean,
    ): JsonObject? {
        if (depth > 12) return null
        return when (node) {
            is JsonObject -> {
                if (match(node)) {
                    node
                } else {
                    node.values.firstNotNullOfOrNull { findObject(it, depth + 1, match) }
                }
            }
            is JsonArray -> {
                node.firstNotNullOfOrNull { findObject(it, depth + 1, match) }
            }
            else -> {
                null
            }
        }
    }
}
