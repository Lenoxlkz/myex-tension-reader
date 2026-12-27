package eu.kanade.tachiyomi.extension.es.olympus.generated

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Generado por scripts/openapi-to-kotlin.py desde OpenAPI saneado. No editar a mano. */

@Serializable
data class Error(
    val code: String? = null,
    val error: String? = null,
    val message: String? = null,
    val status: Int? = null,
)

@Serializable
data class PostCapitulosChaptersReadRequest(
    @SerialName("chapter_id")
    val chapterId: Int,
    val type: String,
)

@Serializable
data class PostViewsTrackRequest(
    val chapterId: Int,
    val type: String,
)
