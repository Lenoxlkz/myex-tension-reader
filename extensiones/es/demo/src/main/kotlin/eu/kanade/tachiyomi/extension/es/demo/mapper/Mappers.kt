package eu.kanade.tachiyomi.extension.es.demo.mapper

import eu.kanade.tachiyomi.extension.es.demo.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PageDto
import eu.kanade.tachiyomi.extension.es.demo.dto.SuggestionDto
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga

/** Mapeadores DTO -> modelos de Mihon, aislados y probables con fixtures. */

fun MangaSummaryDto.toSManga(): SManga = SManga.create().apply {
    url = "/manga/$slug"
    title = this@toSManga.title
    thumbnail_url = coverUrl
}

fun MangaDetailDto.toSManga(): SManga = SManga.create().apply {
    url = "/manga/$slug"
    title = this@toSManga.title
    thumbnail_url = coverUrl
    author = this@toSManga.author
    artist = this@toSManga.artist
    description = this@toSManga.description
    genre = genres.joinToString(", ").ifBlank { null }
    status = when (this@toSManga.status?.lowercase()) {
        "ongoing", "en curso" -> SManga.ONGOING
        "completed", "completado" -> SManga.COMPLETED
        "hiatus", "pausado" -> SManga.ON_HIATUS
        "cancelled", "cancelado" -> SManga.CANCELLED
        else -> SManga.UNKNOWN
    }
    initialized = true
}

fun ChapterDto.toSChapter(): SChapter = SChapter.create().apply {
    url = "/chapter/$id"
    name = title ?: number?.let { "Capítulo $it" } ?: "Capítulo"
    chapter_number = number?.toFloat() ?: -1f
    date_upload = publishedAt ?: 0L
}

fun PageDto.toPage(): Page = Page(index, imageUrl = imageUrl)

/** Sugerencia predictiva -> resumen; descarta sugerencias sin título ni destino. */
fun SuggestionDto.toSummaryOrNull(): MangaSummaryDto? {
    val destino = slug.ifBlank { url?.substringAfterLast('/') ?: "" }
    if (title.isBlank() || destino.isBlank()) return null
    return MangaSummaryDto(id = id.ifBlank { destino }, slug = destino, title = title, coverUrl = coverUrl)
}

private fun normalizar(texto: String): String =
    java.text.Normalizer.normalize(texto.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

/**
 * Último recurso de búsqueda: filtrar localmente sobre listas ya conocidas
 * (populares/recientes/ranking/tendencia). Límites: solo encuentra lo que
 * esas listas traigan en las páginas consultadas; no es búsqueda del sitio.
 */
fun filtrarLocal(items: List<MangaSummaryDto>, query: String): List<MangaSummaryDto> {
    val q = normalizar(query.trim())
    if (q.isBlank()) return emptyList()
    return items.distinctBy { it.slug }.filter { normalizar(it.title).contains(q) }
}
