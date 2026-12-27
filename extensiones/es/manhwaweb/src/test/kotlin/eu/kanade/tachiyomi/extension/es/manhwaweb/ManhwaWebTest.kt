package eu.kanade.tachiyomi.extension.es.manhwaweb

import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.DetailDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.LibraryDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.NuevosDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.PagesDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixtures saneadas del HAR 2026-12-27 y de la API pública. */
class ManhwaWebTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/fixtures/$name")).readText()

    @Test
    fun `populares mapea top con formato de biblioteca heredado`() {
        val dto = json.decodeFromString<NuevosDto>(fixture("nuevos.json"))
        val mangas = (dto.top.esp + dto.top.raw).map { it.toSManga() }
        assertEquals(4, mangas.size)
        assertTrue(mangas.all { it.url.startsWith("manhwa/") })
        assertTrue(mangas.all { it.thumbnailUrl!!.startsWith("https://img") })
    }

    @Test
    fun `recientes mapea las tres listas`() {
        val dto = json.decodeFromString<LatestDto>(fixture("latest.json"))
        assertEquals(2, dto.data.esp.size)
        assertTrue(dto.data.esp.first().toSManga().url.startsWith("manhwa/"))
    }

    @Test
    fun `busqueda biblioteca mapea real_id y paginacion`() {
        val dto = json.decodeFromString<LibraryDto>(fixture("library.json"))
        assertEquals(5, dto.data.size)
        assertEquals(false, dto.hasNextPage)
        assertTrue(dto.data.first().toSManga().url.contains("_"))
    }

    @Test
    fun `detalle y capitulos con url heredada de lector`() {
        val dto = json.decodeFromString<DetailDto>(fixture("detail.json"))
        val manga = dto.toSManga()
        assertEquals("Jujutsu Kaisen Sousen", manga.title)
        assertTrue(manga.url.startsWith("manhwa/jujutsu-kaisen-sousen_"))
        assertTrue(manga.genres!!.contains("Drama"))
        val chapters = dto.toChapters()
        assertEquals(1, chapters.size)
        assertEquals("/leer/jujutsu-kaisen-sousen_1789616390946-1_01", chapters.first().url)
        assertEquals(1.0, chapters.first().number, 0.0)
    }

    @Test
    fun `paginas absolutas en orden`() {
        val dto = json.decodeFromString<PagesDto>(fixture("pages.json"))
        assertEquals(3, dto.images.size)
        assertTrue(dto.images.all { it.startsWith("https://img2mw.xyz/") })
    }

    @Test
    fun `realId desde formatos de biblioteca`() {
        assertEquals("abc_123", ManhwaWebSource.realIdFromUrl("manhwa/abc_123"))
        assertEquals("abc_123", ManhwaWebSource.realIdFromUrl("/manga/abc_123"))
        assertEquals("abc_123", ManhwaWebSource.realIdFromUrl("abc_123"))
    }
}
