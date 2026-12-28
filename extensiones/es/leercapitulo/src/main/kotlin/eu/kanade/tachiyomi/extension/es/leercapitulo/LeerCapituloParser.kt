package eu.kanade.tachiyomi.extension.es.leercapitulo

import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.utils.tryParseDate
import org.jsoup.nodes.Document
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Parsers HTML de LeerCapitulo (clases `lc-*`), desde el HAR con
 * cuerpos del 2026-12-27. Sin API JSON: todo vive en el HTML.
 * Tendencia viene en el propio inicio (sección «Tendencias»,
 * `.lc-slide`), sin petición aparte registrada.
 */
internal object LeerCapituloParser {
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val chapterNumberRegex = Regex("""(\d+(?:\.\d+)?)""")

    /** Tendencia del inicio: carrusel `.lc-slide`. */
    fun parsePopular(document: Document): List<SManga> = document
        .select(".lc-slide")
        .mapNotNull { slide ->
            val name = slide.selectFirst("a.lc-slide-name") ?: return@mapNotNull null
            SManga.create().apply {
                setUrlWithoutDomain(name.absUrl("href"))
                title = name.text()
                thumbnailUrl = slide.selectFirst("img")?.absUrl("src")
            }
        }.distinctBy { it.url }

    /** Últimos capítulos agregados del inicio, sin repetir obra. */
    fun parseLatest(document: Document): List<SManga> = document
        .select("article.lc-release")
        .mapNotNull { release ->
            val name = release.selectFirst("a.lc-release-title") ?: return@mapNotNull null
            SManga.create().apply {
                setUrlWithoutDomain(name.absUrl("href"))
                title = name.text()
                thumbnailUrl = release.selectFirst("img")?.absUrl("src")
            }
        }.distinctBy { it.url }

    /** Catálogo / búsqueda `/manga/`: tarjetas + paginación. */
    fun parseCatalog(document: Document): Pair<List<SManga>, Boolean> {
        val mangas =
            document
                .select("article.lc-card")
                .mapNotNull { card ->
                    val name = card.selectFirst("a.lc-card-name") ?: return@mapNotNull null
                    SManga.create().apply {
                        setUrlWithoutDomain(name.absUrl("href"))
                        title = name.text()
                        thumbnailUrl = card.selectFirst("img")?.absUrl("src")
                    }
                }.distinctBy { it.url }
        val hasNext = document.selectFirst("a.page-link[rel=next]") != null
        return mangas to hasNext
    }

    fun parseDetails(document: Document): SManga = SManga.create().apply {
        title = document.selectFirst("h1")?.text().orEmpty()
        thumbnailUrl = document.selectFirst(".lc-cover-lg img")?.absUrl("src")
        altTitles =
            document
                .selectFirst("h1 + p.lc-muted")
                ?.text()
                ?.split(" · ")
                ?.filter { it.isNotBlank() }
                .orEmpty()
        description =
            document
                .selectFirst("#sinopsis p:not(.lc-muted)")
                ?.wholeText()
                ?.trim()
        genres =
            document
                .select("a.badge[href^='/manga/?genre='], a.badge[href^='/manga/?theme=']")
                .map { it.text() }
                .distinct()
        author = document.fact("Autor")
        artist = document.fact("Dibujo")
        status = document.fact("Estado").toStatus()
    }

    fun parseChapters(document: Document): List<SChapter> = document.select("a.lc-chapter-row").map { row ->
        SChapter.create().apply {
            setUrlWithoutDomain(row.absUrl("href"))
            name = row.selectFirst(".n")?.text().orEmpty()
            number = chapterNumberRegex
                .find(name)
                ?.groupValues
                ?.get(1)
                ?.toFloatOrNull() ?: -1f
            dateUpload =
                dateFormat.tryParseDate(
                    row.selectFirst(".d")?.text(),
                    ZoneOffset.UTC,
                )
        }
    }

    /** Páginas del lector: `#lcPages img[data-src]` (carga progresiva). */
    fun parsePages(document: Document): List<Page> = document
        .select("#lcPages img")
        .mapNotNull { img ->
            val url = img.absUrl("data-src").ifBlank { img.absUrl("src") }
            url.takeIf { it.isNotBlank() }
        }.mapIndexed { index, url -> Page(index, imageUrl = url) }

    private fun Document.fact(label: String): String? = select(".lc-facts li")
        .firstOrNull { it.selectFirst(".k")?.text() == label }
        ?.children()
        ?.lastOrNull()
        ?.text()
        ?.takeIf { it.isNotBlank() }

    private fun String?.toStatus(): SManga.Status = when (this?.trim()) {
        "Ongoing" -> SManga.Status.ONGOING
        "Paused" -> SManga.Status.ON_HIATUS
        "Completed" -> SManga.Status.COMPLETED
        "Cancelled" -> SManga.Status.CANCELLED
        else -> SManga.Status.UNKNOWN
    }
}
