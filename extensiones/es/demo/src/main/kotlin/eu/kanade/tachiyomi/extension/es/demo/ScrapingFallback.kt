package eu.kanade.tachiyomi.extension.es.demo

import eu.kanade.tachiyomi.extension.es.demo.dto.MangaSummaryDto
import org.jsoup.Jsoup

/**
 * FALLBACK de scraping, marcado y aislado: solo para datos que la API no
 * exponga. Cada uso debe llevar un comentario FALLBACK con el motivo, para
 * poder retirarlo cuando la API lo cubra.
 */
object ScrapingFallback {
    /** FALLBACK: ejemplo de extracción mínima; sustituir o borrar. */
    fun extractTitle(html: String): String? = Jsoup
        .parse(html)
        .selectFirst("h1")
        ?.text()
        ?.trim()
        ?.ifBlank { null }

    /**
     * FALLBACK: resultados de la página web de búsqueda. Ajusta los
     * selectores al HTML real; cada tarjeta debe dar título, slug y portada.
     */
    fun extractSearchResults(html: String): List<MangaSummaryDto> = Jsoup
        .parse(html)
        .select("a[href*=/manga/]")
        .mapNotNull { link ->
            val slug = link.attr("href").substringAfterLast('/').substringBefore('?')
            val title =
                link.selectFirst("img")?.attr("alt")?.ifBlank { null }
                    ?: link.text().trim().ifBlank { null }
            if (slug.isBlank() || title == null) {
                null
            } else {
                MangaSummaryDto(
                    id = slug,
                    slug = slug,
                    title = title,
                    coverUrl = link.selectFirst("img")?.absUrl("src")?.ifBlank { null },
                )
            }
        }.distinctBy { it.slug }
}
