package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.GeneratedOlympusApiAdapter
import eu.kanade.tachiyomi.extension.es.olympus.api.NuxtPayload
import eu.kanade.tachiyomi.extension.es.olympus.api.OlympusRankingsParser
import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.generated.GetCapitulosSeriesChaptersResponse200
import eu.kanade.tachiyomi.extension.es.olympus.generated.GetDetalleSeriesListResponse200
import eu.kanade.tachiyomi.extension.es.olympus.mapper.filtrarLocal
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSChapter
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Formas reales del HAR v2 con cuerpos, fixtures saneadas (sin datos
 * de cuenta): detalle/lector SSR, capítulos y lista con DTOs
 * generados, búsqueda local sobre la lista y fechas ISO.
 */
class RealPayloadTest {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    private fun fixture(name: String): String = checkNotNull(javaClass.getResource("/fixtures/$name")).readText()

    @Test
    fun `detalle SSR real mapea campos del payload`() {
        val payload = NuxtPayload.seriesDetail(fixture("detail-payload-real.json"))
        assertEquals("Colorista", payload.name)
        assertEquals("Activo", payload.status?.name)
        assertEquals("comic", payload.type)
        assertTrue(payload.cover!!.startsWith("/img/240/"))
        assertEquals(listOf("Acción", "Apocalíptico"), payload.genres.map { it.name.trim() })
        assertEquals(60, payload.chapterCount)
    }

    @Test
    fun `rankings real mapea dto y paginacion en raiz`() {
        val page = OlympusRankingsParser.parse(fixture("rankings-real.json"))
        assertEquals(1, page.page)
        assertTrue(page.hasNext)
        assertEquals(3, page.items.size)
        val first = page.items.first()
        assertEquals("743", first.id)
        assertEquals("20-225-2sabueso13424", first.slug)
        assertEquals("comic", first.type)
        assertTrue(first.coverUrl!!.startsWith("https://olympusxyz.com/img/360/"))
    }

    @Test
    fun `lector SSR real devuelve paginas absolutas en orden`() {
        val reader = NuxtPayload.reader(fixture("reader-payload-real.json"))
        assertEquals("1", reader.chapter.name)
        assertEquals(2, reader.chapter.pages.size)
        assertTrue(reader.chapter.pages.all { it.startsWith("https://img.imolbl1.site/comics/") })
        assertTrue(reader.chapter.pages[0].endsWith("/01.webp"))
        assertEquals("2", reader.nextChapter?.name)
    }

    @Test
    fun `devalue crudo de detalle se desenvuelve`() {
        val html =
            """
            <html><script id="__NUXT_DATA__" type="application/json">
            [{"data":1,"state":2},["ShallowReactive",3],{"${'$'}suser":-1},
            {"/series/comic-obra-x":4},{"data":5},
            {"id":6,"name":7,"summary":8,"slug":9,"status":10,"genres":11,"cover":14,"type":15},
            42,"Obra X","Sinopsis","obra-x",{"id":16,"name":17},[12,13],
            {"name":18,"id":19},{"name":20,"id":21},"/img/240/x.webp","comic",
            1,"Activo","Acción ",1,"Drama",2]
            </script></html>
            """.trimIndent()
        val payload = NuxtPayload.seriesDetail(html)
        assertEquals("Obra X", payload.name)
        assertEquals("obra-x", payload.slug)
        assertEquals(listOf("Acción", "Drama"), payload.genres.map { it.name.trim() })
    }

    @Test
    fun `devalue crudo de lector desenvuelve paginas`() {
        val html =
            """
            <html><script id="__NUXT_DATA__" type="application/json">
            [{"data":1},["ShallowReactive",2],
            {"/series/comic-obra-x/capitulo/1":3},
            {"chapter":4,"series_id":5,"comic":6},
            {"id":7,"name":8,"pages":9,"type":10},99,
            {"id":11,"name":12,"slug":13},1000,"1",[14,15],"comic",99,
            "Obra X","obra-x","https://img.example/01.webp","https://img.example/02.webp"]
            </script></html>
            """.trimIndent()
        val reader = NuxtPayload.reader(html)
        assertEquals(
            listOf("https://img.example/01.webp", "https://img.example/02.webp"),
            reader.chapter.pages,
        )
    }

    @Test
    fun `capitulos reales con DTO generado y meta`() {
        val response =
            json.decodeFromString<GetCapitulosSeriesChaptersResponse200>(
                fixture("chapters-real.json"),
            )
        assertEquals(1, response.meta.currentPage)
        assertEquals(1, response.meta.lastPage)
        assertEquals(11, response.meta.total)
        val first = response.data.first()
        assertEquals("11", first.name)
        assertEquals(null, first.team)
        val chapter =
            ChapterDto(
                id = first.id.toString(),
                number = first.name.toDoubleOrNull(),
                publishedAt = GeneratedOlympusApiAdapter.parseIsoMillis(first.publishedAt),
                name = first.name,
                seriesSlug = "obra-x",
            ).toSChapter()
        assertEquals("Capítulo 11", chapter.name)
        assertEquals(11.0, chapter.number!!, 0.0)
        assertEquals("/series/comic-obra-x/capitulo/11", chapter.url)
        assertTrue(chapter.dateUpload > 0L)
    }

    @Test
    fun `lista real alimenta la busqueda local`() {
        val response =
            json.decodeFromString<GetDetalleSeriesListResponse200>(
                fixture("series-list-real.json"),
            )
        val pool =
            response.data.map {
                MangaSummaryDto(
                    id = it.id.toString(),
                    slug = it.slug,
                    title = it.name,
                    coverUrl = it.cover,
                    type = it.type,
                )
            }
        assertEquals(2, pool.size)
        assertTrue(pool.all { it.coverUrl!!.startsWith("/img/120/") })
        assertEquals(1, filtrarLocal(pool, "cronicas").size)
        assertTrue(filtrarLocal(pool, "no-existe-esto").isEmpty())
    }

    @Test
    fun `fecha ISO con microsegundos parsea`() {
        val millis = GeneratedOlympusApiAdapter.parseIsoMillis("2023-04-27T14:25:13.000000Z")
        assertEquals(1682605513000L, millis)
        assertEquals(null, GeneratedOlympusApiAdapter.parseIsoMillis("no-es-fecha"))
    }
}
