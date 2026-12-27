package eu.kanade.tachiyomi.extension.es.demo

import eu.kanade.tachiyomi.extension.es.demo.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.demo.mapper.filtrarLocal
import eu.kanade.tachiyomi.extension.es.demo.mapper.toSummaryOrNull
import eu.kanade.tachiyomi.extension.es.demo.mapper.toSChapter
import eu.kanade.tachiyomi.extension.es.demo.mapper.toSManga
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas con fixtures saneados: sin red, sin cookies, sin tokens. */
class MapperTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/fixtures/$name")).readText()

    @Test
    fun `populares tolera campos nuevos y mapea`() {
        val dto = json.decodeFromString<PopularDto>(fixture("popular.json"))
        assertTrue(dto.hasNext)
        val manga = dto.items.single().toSManga()
        assertEquals("Obra ficticia", manga.title)
        assertEquals("/manga/obra-ficticia", manga.url)
    }

    @Test
    fun `detalle mapea estado y generos`() {
        val dto = json.decodeFromString<MangaDetailDto>(fixture("detail.json"))
        val manga = dto.toSManga()
        assertEquals("Autora Ficticia", manga.author)
        assertEquals("Acción, Drama", manga.genre)
    }

    @Test
    fun `sugerencias predictivas mapean y descartan sin destino`() {
        val dto = json.decodeFromString<PredictiveSearchDto>(fixture("predictive.json"))
        val items = dto.items.mapNotNull { it.toSummaryOrNull() }
        assertEquals(listOf("obra-ficticia", "otra-obra"), items.map { it.slug })
    }

    @Test
    fun `filtro local ignora tildes y duplicados`() {
        val pool = listOf(
            MangaSummaryDto(id = "1", slug = "accion-total", title = "Acción total"),
            MangaSummaryDto(id = "1", slug = "accion-total", title = "Acción total"),
            MangaSummaryDto(id = "2", slug = "drama", title = "Drama"),
        )
        assertEquals(1, filtrarLocal(pool, "accion").size)
    }

    @Test
    fun `capitulos sin titulo usan el numero`() {
        val chapters = json.decodeFromString<List<ChapterDto>>(fixture("chapters.json"))
        assertEquals("Capítulo 2.0", chapters[1].toSChapter().name)
    }
}
