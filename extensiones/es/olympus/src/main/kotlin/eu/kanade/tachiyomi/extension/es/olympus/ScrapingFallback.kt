package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import org.jsoup.Jsoup

/**
 * FALLBACK de scraping, marcado y aislado: solo para la estrategia
 * WEB_HTML de la cadena de búsqueda y datos que la API no exponga.
 *
 * Olympus no tiene buscador web, así que esta estrategia NO está
 * activa en OlympusSource; queda como plantilla compartida con la
 * demo (selectores genéricos, no los de Olympus). El scraping real
 * de Olympus es el payload SSR Nuxt (api/NuxtPayload.kt).
 */
object ScrapingFallback {
    /**
     * FALLBACK: resultados de la página web de búsqueda. Cada tarjeta debe
     * dar título, slug y portada.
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
