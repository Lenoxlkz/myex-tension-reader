package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PageDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.RankingDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.TrendingDto
import eu.kanade.tachiyomi.extension.es.olympus.mapper.filtrarLocal
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toPage
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSChapter
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSManga
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSummaryOrNull
import keiyoushi.source.model.SManga
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de mapeo con fixtures sintéticos por flujo; las formas
 * reales saneadas del HAR v2 viven en RealPayloadTest.
 */
class MapperTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    private fun fixture(name: String): String = checkNotNull(javaClass.getResource("/fixtures/$name")).readText()

    @Test
    fun `populares tolera campos nuevos y mapea`() {
        val dto = json.decodeFromString<PopularDto>(fixture("popular.json"))
        assertTrue(dto.hasNext)
        val manga = dto.items.single().toSManga()
        assertEquals("Obra ficticia", manga.title)
        assertEquals("/series/comic-obra-ficticia", manga.url)
        assertEquals("https://example.com/cover.jpg", manga.thumbnailUrl)
        assertEquals("obra-ficticia", OlympusSource.slugFromUrl(manga.url))
    }

    @Test
    fun `recientes ranking tendencia y busqueda mapean listas`() {
        val latest = json.decodeFromString<LatestDto>(fixture("latest.json"))
        assertEquals("obra-reciente", latest.items.single().slug)
        val ranking = json.decodeFromString<RankingDto>(fixture("ranking.json"))
        assertEquals(9.5, ranking.items.single().rating!!, 0.0)
        assertTrue(ranking.hasNext)
        val trending = json.decodeFromString<TrendingDto>(fixture("trending.json"))
        assertEquals(
            "Obra tendencia",
            trending.items
                .single()
                .toSManga()
                .title,
        )
        val search = json.decodeFromString<SearchDto>(fixture("search.json"))
        assertEquals(
            "/series/comic-obra-buscada",
            search.items
                .single()
                .toSManga()
                .url,
        )
    }

    @Test
    fun `detalle mapea estado generos y creditos`() {
        val dto = json.decodeFromString<MangaDetailDto>(fixture("detail.json"))
        val manga = dto.toSManga()
        assertEquals("Autora Ficticia", manga.author)
        assertEquals("Artista Ficticio", manga.artist)
        assertEquals("Sinopsis ficticia.", manga.description)
        assertEquals(listOf("Acción", "Drama"), manga.genres)
        assertEquals(SManga.Status.ONGOING, manga.status)
        assertTrue(manga.initialized)
    }

    @Test
    fun `sugerencias predictivas mapean y descartan sin destino`() {
        val dto = json.decodeFromString<PredictiveSearchDto>(fixture("predictive.json"))
        val items = dto.items.mapNotNull { it.toSummaryOrNull() }
        assertEquals(listOf("obra-ficticia", "otra-obra"), items.map { it.slug })
    }

    @Test
    fun `filtro local ignora tildes y duplicados`() {
        val pool =
            listOf(
                MangaSummaryDto(id = "1", slug = "accion-total", title = "Acción total"),
                MangaSummaryDto(id = "1", slug = "accion-total", title = "Acción total"),
                MangaSummaryDto(id = "2", slug = "drama", title = "Drama"),
            )
        assertEquals(1, filtrarLocal(pool, "accion").size)
        assertTrue(filtrarLocal(pool, "  ").isEmpty())
    }

    @Test
    fun `capitulos sin titulo usan el numero`() {
        val chapters = json.decodeFromString<List<ChapterDto>>(fixture("chapters.json"))
        assertEquals("Capítulo 2.0", chapters[1].toSChapter().name)
        assertEquals(1.0, chapters[0].toSChapter().number!!, 0.0)
        assertEquals("/chapter/c1", chapters[0].toSChapter().url)
    }

    @Test
    fun `paginas mapean indice e imagen`() {
        val pages =
            json
                .decodeFromString<List<PageDto>>(fixture("pages.json"))
                .map { it.toPage() }
        assertEquals(listOf(0, 1), pages.map { it.index })
        assertEquals("https://example.com/p1.jpg", pages[1].imageUrl)
    }

    @Test
    fun `fallback html extrae tarjetas sin duplicar`() {
        val items = ScrapingFallback.extractSearchResults(fixture("search.html"))
        assertEquals(listOf("obra-html", "otra-html"), items.map { it.slug })
        assertEquals("Obra HTML", items[0].title)
    }
}
