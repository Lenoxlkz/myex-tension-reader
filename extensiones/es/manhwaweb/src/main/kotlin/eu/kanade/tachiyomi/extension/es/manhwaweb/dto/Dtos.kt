package eu.kanade.tachiyomi.extension.es.manhwaweb.dto

import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs reales de la API de ManhwaWeb (HAR 2026-12-27 con cuerpos para
 * inicio/recientes/biblioteca; detalle y páginas verificados contra la
 * API pública sin sesión, porque el HAR no abrió detalle ni lector).
 * Sin credenciales: el HAR solo traía cookies de analytics, ignoradas.
 */

@Serializable
class NuevosDto(
    @SerialName("top") val top: TopDto = TopDto(),
)

@Serializable
class TopDto(
    @SerialName("manhwas_esp") val esp: List<TopItemDto> = emptyList(),
    @SerialName("manhwas_raw") val raw: List<TopItemDto> = emptyList(),
)

@Serializable
class TopItemDto(
    val link: String = "",
    @SerialName("numero") val views: Long = 0,
    val name: String = "",
    @SerialName("imagen") val thumbnail: String? = null,
) {
    val realId: String get() = link.trim('/').substringAfterLast('/')

    fun toSManga(): SManga = SManga.create().apply {
        title = name
        thumbnailUrl = thumbnail
        url = "manhwa/$realId"
    }
}

@Serializable
class LatestDto(
    @SerialName("manhwas") val data: LatestDataDto = LatestDataDto(),
)

@Serializable
class LatestDataDto(
    @SerialName("_manhwas") val all: List<LatestItemDto> = emptyList(),
    @SerialName("manhwas_esp") val esp: List<LatestItemDto> = emptyList(),
    @SerialName("manhwas_raw") val raw: List<LatestItemDto> = emptyList(),
)

@Serializable
class LatestItemDto(
    @SerialName("create") val latestChapterDate: Long = 0,
    @SerialName("id_rel") val realId: String = "",
    @SerialName("name_manhwa") val name: String = "",
    @SerialName("img") val thumbnail: String? = null,
) {
    fun toSManga(): SManga = SManga.create().apply {
        title = name
        thumbnailUrl = thumbnail
        url = "manhwa/$realId"
    }
}

@Serializable
class LibraryDto(
    val data: List<LibraryItemDto> = emptyList(),
    @SerialName("next") val hasNextPage: Boolean = false,
)

@Serializable
class LibraryItemDto(
    @SerialName("real_id") val realId: String = "",
    @SerialName("_id") val id: String = "",
    @SerialName("the_real_name") val name: String = "",
    @SerialName("name_esp") val nameEsp: String? = null,
    @SerialName("_imagen") val thumbnail: String? = null,
    @SerialName("_status") val status: String? = null,
) {
    fun toSManga(): SManga = SManga.create().apply {
        title = nameEsp?.takeIf { it.isNotBlank() } ?: name
        thumbnailUrl = thumbnail
        url = "manhwa/${realId.ifBlank { id }}"
    }
}

@Serializable
class DetailDto(
    @SerialName("_id") val id: String = "",
    @SerialName("real_id") val realId: String = "",
    @SerialName("name_esp") val title: String = "",
    @SerialName("the_real_name") val realName: String? = null,
    @SerialName("_sinopsis") val description: String? = null,
    @SerialName("_status") val status: String? = null,
    @SerialName("_imagen") val thumbnail: String? = null,
    @SerialName("_categoris") val categories: List<Map<String, String>> = emptyList(),
    @SerialName("autor") val authors: List<CreatorDto> = emptyList(),
    @SerialName("artista") val artists: List<CreatorDto> = emptyList(),
    @SerialName("others_name") val otherNames: List<String> = emptyList(),
    val chapters: List<ChapterDto> = emptyList(),
) {
    fun toSManga(): SManga = SManga.create().apply {
        url = "manhwa/${realId.ifBlank { id }}"
        title = this@DetailDto.title.ifBlank { realName.orEmpty() }
        thumbnailUrl = thumbnail
        description = this@DetailDto.description
        altTitles = otherNames.filter { it.isNotBlank() }
        status =
            when (this@DetailDto.status) {
                "publicandose" -> SManga.Status.ONGOING
                "finalizado" -> SManga.Status.COMPLETED
                else -> SManga.Status.UNKNOWN
            }
        genres = categories.flatMap { it.values }.map { it.trim() }.filter { it.isNotEmpty() }
        author = authors.joinToString { it.name }.ifEmpty { null }
        artist = artists.joinToString { it.name }.ifEmpty { null }
        initialized = true
    }

    fun toChapters(): List<SChapter> = chapters
        .flatMap { chapter ->
            chapter.versions.mapNotNull { version -> version.toSChapter(chapter.number, id, realId) }
        }
        .sortedByDescending { it.number }
}

@Serializable
class CreatorDto(
    val name: String = "",
)

@Serializable
class ChapterDto(
    @SerialName("chapter") val number: Double = 0.0,
    val versions: List<ChapterVersionDto> = emptyList(),
)

@Serializable
class ChapterVersionDto(
    val link: String = "",
    val joint: List<CreatorDto> = emptyList(),
    val create: Long? = null,
) {
    fun toSChapter(
        chapterNo: Double,
        id: String,
        realId: String,
    ): SChapter? {
        // Versiones sin fecha = capítulo aún no publicado.
        val date = create ?: return null
        return SChapter.create().apply {
            name = "Capítulo ${chapterNo.toString().removeSuffix(".0")}"
            number = chapterNo
            dateUpload = date
            // Formato heredado de Keiyoushi: /leer/<real_id>-<cap>[_<versión>]
            setUrlWithoutDomain(link.replace(id, realId))
            scanlators = joint.map { it.name.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf("ManhwaWeb Bot") }
        }
    }
}

@Serializable
class PagesDto(
    @SerialName("img") val images: List<String> = emptyList(),
)
