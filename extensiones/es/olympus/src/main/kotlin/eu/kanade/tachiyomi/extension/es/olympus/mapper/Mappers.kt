package eu.kanade.tachiyomi.extension.es.olympus.mapper

import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PageDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SuggestionDto
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga

/**
 * Mapeadores DTO -> modelos KeiSource, aislados y probables con
 * fixtures. Las URL son las rutas reales del sitio (HAR v2):
 * serie `/series/{type}-{slug}`, lector
 * `/series/{type}-{slug}/capitulo/{name}`. OlympusSource extrae el
 * slug de la primera y pasa la segunda tal cual a páginas.
 */

fun MangaSummaryDto.toSManga(): SManga = SManga(
    url = "/series/$type-$slug",
    title = title,
    thumbnailUrl = coverUrl,
)

fun MangaDetailDto.toSManga(): SManga = SManga(
    url = "/series/$type-$slug",
    title = title,
    thumbnailUrl = coverUrl,
    author = author,
    artist = artist,
    description = description,
    genres = genres,
    status =
    when (status?.trim()?.lowercase()) {
        "activo", "ongoing", "en curso", "en emisión", "en emision" -> SManga.Status.ONGOING
        "finalizado", "completed", "completado" -> SManga.Status.COMPLETED
        "hiatus", "pausado", "en pausa" -> SManga.Status.ON_HIATUS
        "cancelled", "cancelado" -> SManga.Status.CANCELLED
        else -> SManga.Status.UNKNOWN
    },
    initialized = true,
)

fun ChapterDto.toSChapter(): SChapter = SChapter(
    url =
    if (seriesId != null) {
        // Formato heredado de Keiyoushi (`mangaId/chapterId`): así
        // Mihon reconoce los capítulos ya guardados en biblioteca.
        "$seriesId/$id"
    } else if (seriesSlug != null) {
        "/series/$seriesType-$seriesSlug/capitulo/${name ?: id}"
    } else {
        "/chapter/$id"
    },
    name =
    title ?: name?.let { raw ->
        if (raw.toDoubleOrNull() != null) "Capítulo $raw" else raw
    } ?: number?.let { "Capítulo $it" } ?: "Capítulo",
    number = number,
    dateUpload = publishedAt ?: 0L,
    language = language,
)

fun PageDto.toPage(): Page = Page(index, imageUrl = imageUrl)

/** Sugerencia predictiva -> resumen; descarta sin título ni destino. */
fun SuggestionDto.toSummaryOrNull(): MangaSummaryDto? {
    val destino = slug.ifBlank { url?.substringAfterLast('/')?.substringBefore('?') ?: "" }
    if (title.isBlank() || destino.isBlank()) return null
    return MangaSummaryDto(
        id = id.ifBlank { destino },
        slug = destino,
        title = title,
        coverUrl = coverUrl,
    )
}

private fun normalizar(texto: String): String = java.text.Normalizer
    .normalize(texto.lowercase(), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "")

/**
 * Filtro local por texto (sin tildes). En Olympus es LA búsqueda:
 * el sitio no tiene buscador, así que se aplica sobre el catálogo
 * completo de `GET /api/series/list` (ver adaptador).
 */
fun filtrarLocal(
    items: List<MangaSummaryDto>,
    query: String,
): List<MangaSummaryDto> {
    val q = normalizar(query.trim())
    if (q.isBlank()) return emptyList()
    return items.distinctBy { it.slug }.filter { normalizar(it.title).contains(q) }
}
