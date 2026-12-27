package eu.kanade.tachiyomi.extension.es.olympus.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO internos que consumen la fuente, los mapeadores y la búsqueda.
 * El adaptador convierte a estos desde los DTO generados de la API
 * (`generated/`, OpenAPI saneado HAR v1+v2) y desde el payload SSR
 * Nuxt de detalle/lector (abajo). Campos desconocidos se ignoran.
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
    /** `comic` o `novel`: forma la ruta real `/series/{type}-{slug}`. */
    val type: String = "comic",
)

/** Populares (= ranking), recientes, ranking, tendencia y búsqueda. */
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
    val type: String = "comic",
)

@Serializable
data class ChapterDto(
    val id: String,
    val number: Double? = null,
    val title: String? = null,
    val publishedAt: Long? = null,
    val language: String? = null,
    /** Nombre crudo del sitio (`name`): número como texto o texto corto. */
    val name: String? = null,
    /** Slug y tipo de la serie: forman la ruta real del lector. */
    val seriesSlug: String? = null,
    /** Id numérico de la serie: forma la URL heredada de Keiyoushi. */
    val seriesId: String? = null,
    val seriesType: String = "comic",
)

@Serializable
data class PageDto(
    val index: Int,
    val imageUrl: String,
)

/**
 * Sugerencias predictivas. Olympus NO tiene buscador ni predictiva
 * (confirmado por Abraham y sin parámetros en los HAR): estos DTO
 * quedan solo porque la cadena de búsqueda es plantilla compartida
 * con la demo; la estrategia PREDICTIVE no se activa en Olympus.
 */
@Serializable
data class SuggestionDto(
    val id: String = "",
    val slug: String = id,
    val title: String = "",
    val coverUrl: String? = null,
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

/**
 * Rankings/populares reales: `GET /api/rankings?page&period`
 * (`total_ranking`/`monthly_ranking`), cuerpos del HAR inicio→ranking
 * 2026-12-27. Paginación Laravel en la raíz (sin `meta`): 15 por
 * página, `current_page`/`last_page`/`total`. `cover` relativa
 * `/img/240/...` y `cover_srcset` 120w–720w relativos.
 */
@Serializable
data class OlympusRankingsResponseDto(
    @SerialName("current_page")
    val currentPage: Int,
    val data: List<OlympusRankingItemDto> = emptyList(),
    val from: Int? = null,
    @SerialName("last_page")
    val lastPage: Int,
    @SerialName("per_page")
    val perPage: Int? = null,
    val to: Int? = null,
    val total: Int? = null,
)

@Serializable
data class OlympusRankingItemDto(
    val id: Int,
    val name: String,
    val slug: String,
    val status: OlympusNamedDto? = null,
    val cover: String? = null,
    @SerialName("cover_srcset")
    val coverSrcset: String? = null,
    @SerialName("chapter_count")
    val chapterCount: Int? = null,
    val type: String = "comic",
    @SerialName("total_views")
    val totalViews: Long? = null,
    @SerialName("monthly_views")
    val monthlyViews: Long? = null,
)

/**
 * Payload SSR de detalle: `GET /series/{type}-{slug}` (HTML Nuxt,
 * `__NUXT_DATA__` devalue), rama `data[1]["{ruta}"].data`. No existe
 * `GET /api/series/{slug}`. Forma real del HAR v2 con cuerpos.
 * `team` es el equipo de scanlation, no autor/artista: no se mapea
 * como crédito (documentado en el README de la extensión).
 */
@Serializable
data class OlympusSeriesPayloadDto(
    val id: Int,
    val name: String,
    val summary: String? = null,
    val slug: String,
    val status: OlympusNamedDto? = null,
    @SerialName("view_count")
    val viewCount: Long? = null,
    @SerialName("bookmark_count")
    val bookmarkCount: Long? = null,
    @SerialName("like_count")
    val likeCount: Long? = null,
    val rating: Double? = null,
    val genres: List<OlympusNamedDto> = emptyList(),
    @SerialName("created_at")
    val createdAt: String? = null,
    val cover: String? = null,
    @SerialName("cover_srcset")
    val coverSrcset: String? = null,
    val team: OlympusTeamDto? = null,
    val type: String = "comic",
    @SerialName("first_chapter")
    val firstChapter: OlympusChapterRefDto? = null,
    @SerialName("chapter_count")
    val chapterCount: Int? = null,
    @SerialName("is_mature")
    val isMature: Boolean = false,
)

@Serializable
data class OlympusNamedDto(
    val id: Int? = null,
    val name: String,
)

@Serializable
data class OlympusTeamDto(
    val id: Int? = null,
    val name: String,
    val cover: String? = null,
)

@Serializable
data class OlympusChapterRefDto(
    val id: Int,
    val name: String,
)

/**
 * Payload SSR del lector: `GET /series/{type}-{slug}/capitulo/{name}`
 * (el último segmento observado es el nombre/número del capítulo,
 * no su id interno). `chapter.pages` son URLs absolutas de imagen
 * sin query ni firma, en orden de lectura.
 */
@Serializable
data class OlympusReaderPayloadDto(
    val chapter: OlympusReaderChapterDto,
    @SerialName("prev_chapter")
    val prevChapter: OlympusChapterRefDto? = null,
    @SerialName("next_chapter")
    val nextChapter: OlympusChapterRefDto? = null,
    @SerialName("series_id")
    val seriesId: Int? = null,
    val comic: OlympusReaderComicDto? = null,
)

@Serializable
data class OlympusReaderChapterDto(
    val id: Int,
    val name: String,
    val title: String? = null,
    @SerialName("published_at")
    val publishedAt: String? = null,
    val pages: List<String> = emptyList(),
    val type: String = "comic",
    val team: OlympusTeamDto? = null,
)

@Serializable
data class OlympusReaderComicDto(
    val id: Int,
    val name: String,
    val slug: String,
    @SerialName("is_mature")
    val isMature: Boolean = false,
)
