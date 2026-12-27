package eu.kanade.tachiyomi.extension.es.demo.mapper

import eu.kanade.tachiyomi.extension.es.demo.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PageDto
import eu.kanade.tachiyomi.extension.es.demo.dto.SuggestionDto
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga

/** Mapeadores DTO -> modelos KeiSource, aislados y probables con fixtures. */

fun MangaSummaryDto.toSManga(): SManga = SManga(
    url = "/manga/$slug",
    title = title,
    thumbnailUrl = coverUrl,
)

fun MangaDetailDto.toSManga(): SManga = SManga(
    url = "/manga/$slug",
    title = title,
    thumbnailUrl = coverUrl,
    author = author,
    artist = artist,
    description = description,
    genres = genres,
    status =
        when (status?.lowercase()) {
            "ongoing", "en curso" -> SManga.Status.ONGOING
            "completed", "completado" -> SManga.Status.COMPLETED
            "hiatus", "pausado" -> SManga.Status.ON_HIATUS
            "cancelled", "cancelado" -> SManga.Status.CANCELLED
            else -> SManga.Status.UNKNOWN
        },
    initialized = true,
)

fun ChapterDto.toSChapter(): SChapter = SChapter(
    url = "/chapter/$id",
    name = title ?: number?.let { "Capítulo $it" } ?: "Capítulo",
    number = number,
    dateUpload = publishedAt ?: 0L,
    language = language,
)

fun PageDto.toPage(): Page = Page(index, imageUrl = imageUrl)

/** Sugerencia predictiva -> resumen; descarta sugerencias sin título ni destino. */
fun SuggestionDto.toSummaryOrNull(): MangaSummaryDto? {
    val destino = slug.ifBlank { url?.substringAfterLast('/') ?: "" }
    if (title.isBlank() || destino.isBlank()) return null
    return MangaSummaryDto(id = id.ifBlank { destino }, slug = destino, title = title, coverUrl = coverUrl)
}

private fun normalizar(texto: String): String = java.text.Normalizer
    .normalize(texto.lowercase(), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "")

/**
 * Último recurso de búsqueda: filtrar localmente sobre listas ya conocidas
 * (populares/recientes/ranking/tendencia). Límites: solo encuentra lo que
 * esas listas traigan en las páginas consultadas; no es búsqueda del sitio.
 */
fun filtrarLocal(
    items: List<MangaSummaryDto>,
    query: String,
): List<MangaSummaryDto> {
    val q = normalizar(query.trim())
    if (q.isBlank()) return emptyList()
    return items.distinctBy { it.slug }.filter { normalizar(it.title).contains(q) }
}
