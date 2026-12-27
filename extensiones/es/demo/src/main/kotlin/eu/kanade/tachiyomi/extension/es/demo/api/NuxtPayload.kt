package eu.kanade.tachiyomi.extension.es.demo.api

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Payload SSR de Nuxt (`__NUXT_DATA__`, formato devalue), patrón
 * aprendido en la primera extensión real (Olympus, 2026-12-27):
 * algunos sitios no exponen detalle ni páginas del lector por API;
 * viven solo en el HTML renderizado en servidor. Antes de scrapear
 * el DOM, revisar si la página trae este payload: es JSON estructurado
 * con los datos completos de la ficha o del capítulo.
 *
 * Acepta las dos formas: el devalue crudo del HTML (array plano donde
 * los valores son índices a otros elementos, con marcadores tipo
 * `ShallowReactive`) y el payload ya resuelto a objetos (fixtures).
 * Devuelve el árbol ya desenvuelto; cada extensión busca su rama
 * (detalle, lector) y la decodifica a sus DTO. Si no hay payload,
 * falla en voz alta, nunca devuelve vacío silencioso.
 * Ver docs/PATRONES.md.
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

    /** Raíz del payload ya desenvuelta, desde HTML SSR o JSON resuelto. */
    fun root(htmlOrJson: String): JsonElement {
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

    /** Primer objeto del árbol que cumpla [match], o null. */
    fun findObject(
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

    /**
     * Devalue: array plano; objetos/arrays guardan índices (enteros) a
     * otros elementos del array raíz. Marcadores de reactividad de
     * Nuxt (`["ShallowReactive", indice]`) se desenvuelven. Índices
     * negativos son especiales en devalue (-1 = undefined). Ciclos se
     * cortan con null para no colgar el parser.
     */
    private fun unflatten(root: JsonArray): JsonElement = Devalue(root).resolve(0, emptySet())

    private class Devalue(
        private val root: JsonArray,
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
}
