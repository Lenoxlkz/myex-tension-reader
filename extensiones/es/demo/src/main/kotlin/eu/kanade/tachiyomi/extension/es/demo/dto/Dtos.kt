package eu.kanade.tachiyomi.extension.es.demo.dto

import kotlinx.serialization.Serializable

/**
 * DTOs tolerantes de la API: campos desconocidos se ignoran (ver Json en
 * ApiClient) y todo lo opcional tiene valor por defecto. Ajusta los nombres
 * con @SerialName a la respuesta real del sitio.
 */

@Serializable
data class PagedDto<T>(
    val items: List<T> = emptyList(),
    val page: Int = 1,
    val hasNext: Boolean = false,
)

@Serializable
data class MangaSummaryDto(
    val id: String,
    val slug: String = id,
    val title: String,
    val coverUrl: String? = null,
    val rating: Double? = null,
    val updatedAt: Long? = null,
)

/** Populares, recientes, ranking y tendencia comparten forma de lista. */
typealias PopularDto = PagedDto<MangaSummaryDto>
typealias LatestDto = PagedDto<MangaSummaryDto>
typealias RankingDto = PagedDto<MangaSummaryDto>
typealias TrendingDto = PagedDto<MangaSummaryDto>
typealias SearchDto = PagedDto<MangaSummaryDto>

@Serializable
data class MangaDetailDto(
    val id: String,
    val slug: String = id,
    val title: String,
    val coverUrl: String? = null,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
)

@Serializable
data class ChapterDto(
    val id: String,
    val number: Double? = null,
    val title: String? = null,
    val publishedAt: Long? = null,
    val language: String? = null,
)

@Serializable
data class PageDto(
    val index: Int,
    val imageUrl: String,
)

/**
 * Sugerencias del buscador predictivo/instantáneo del sitio: el JSON que
 * devuelve su buscador en vivo mientras escribes (autocompletado), aunque
 * el sitio no tenga endpoint clásico de búsqueda. Formas típicas:
 * lista directa, o envuelta en `suggestions`/`results`/`data`.
 */
@Serializable
data class SuggestionDto(
    val id: String = "",
    val slug: String = id,
    val title: String = "",
    val coverUrl: String? = null,
    /** URL de la obra si la sugerencia no trae id/slug. */
    val url: String? = null,
)

@Serializable
data class PredictiveSearchDto(
    val suggestions: List<SuggestionDto> = emptyList(),
    val results: List<SuggestionDto> = emptyList(),
    val data: List<SuggestionDto> = emptyList(),
) {
    val items: List<SuggestionDto> get() = suggestions.ifEmpty { results }.ifEmpty { data }
}
