package eu.kanade.tachiyomi.extension.es.leercapitulo

import keiyoushi.source.model.SManga
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixtures HTML saneadas del HAR 2026-12-27 (sin cookies ni sesión). */
class LeerCapituloTest {
    private fun fixture(name: String) = Jsoup.parse(
        checkNotNull(javaClass.getResource("/fixtures/$name")).readText(),
        "https://www.leercapitulo.co",
    )

    @Test
    fun `tendencia y recientes del inicio con url de biblioteca heredada`() {
        val document = fixture("home.html")
        val popular = LeerCapituloParser.parsePopular(document)
        assertEquals(2, popular.size)
        assertTrue(popular.all { it.url.matches(Regex("""/manga/[^/]+/[^/]+/""")) })
        assertTrue(popular.all { it.thumbnailUrl!!.contains("/covers/") })

        val latest = LeerCapituloParser.parseLatest(document)
        assertEquals(2, latest.size)
        assertTrue(latest.all { it.url.startsWith("/manga/") })
    }

    @Test
    fun `catalogo mapea tarjetas y paginacion`() {
        val (mangas, hasNext) = LeerCapituloParser.parseCatalog(fixture("catalog.html"))
        assertEquals(2, mangas.size)
        assertTrue(hasNext)
        assertTrue(mangas.first().url.startsWith("/manga/"))
    }

    @Test
    fun `detalle y capitulos con numero y fecha`() {
        val document = fixture("detail.html")
        val manga = LeerCapituloParser.parseDetails(document)
        assertTrue(manga.title.contains("JUJUTSU", ignoreCase = true))
        assertEquals(SManga.Status.ONGOING, manga.status)
        assertEquals("Akutami Gege", manga.author)
        assertTrue(manga.genres!!.isNotEmpty())

        val chapters = LeerCapituloParser.parseChapters(document)
        assertEquals(3, chapters.size)
        assertEquals("/leer/j7wa5id5bb/jujutsu-kaisen-fan-digital-colored-comic/14/", chapters.first().url)
        assertEquals(14.0, chapters.first().number!!, 0.0)
        assertTrue(chapters.first().dateUpload > 0)
    }

    @Test
    fun `paginas del lector desde data-src`() {
        val pages = LeerCapituloParser.parsePages(fixture("reader.html"))
        assertEquals(3, pages.size)
        assertTrue(pages.all { it.imageUrl!!.startsWith("https://") })
        assertEquals(listOf(0, 1, 2), pages.map { it.index })
    }
}
