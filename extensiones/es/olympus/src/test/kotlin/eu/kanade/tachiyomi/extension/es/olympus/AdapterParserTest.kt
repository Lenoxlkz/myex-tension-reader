package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.ApiException
import eu.kanade.tachiyomi.extension.es.olympus.api.OlympusResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Parser puente del adaptador, solo para flujos sin cuerpo en el HAR
 * v2 (rankings, new-chapters, catálogo). JSON sintético: esos cuerpos
 * aún no se capturaron. Capítulos/lista/detalle/lector ya van con
 * DTOs reales (RealPayloadTest).
 */
class AdapterParserTest {
    @Test
    fun `envoltorio data con paginador y campos habituales`() {
        val body =
            """
            {"data":[{"id":7,"slug":"obra-ficticia","title":"Obra ficticia",
            "cover":"https://example.com/c.jpg"}],
            "current_page":1,"last_page":3,"next_page_url":"https://example.com/api?page=2"}
            """.trimIndent()
        val page = OlympusResponseParser.pagedSummaries(body, 1)
        assertEquals("obra-ficticia", page.items.single().slug)
        assertEquals("7", page.items.single().id)
        assertTrue(page.hasNext)
    }

    @Test
    fun `array directo y serie anidada en recientes`() {
        val body =
            """
            [{"id":99,"serie":{"slug":"otra-obra","name":"Otra obra"}}]
            """.trimIndent()
        val page = OlympusResponseParser.pagedSummaries(body, 1)
        assertEquals("otra-obra", page.items.single().slug)
        assertEquals("Otra obra", page.items.single().title)
    }

    @Test
    fun `ultima pagina sin siguiente`() {
        val body = """{"data":[],"current_page":3,"last_page":3,"next_page_url":null}"""
        assertFalse(OlympusResponseParser.pagedSummaries(body, 3).hasNext)
    }

    @Test
    fun `capitulos con numero y epoch en segundos`() {
        val body =
            """
            {"data":[{"id":123,"number":4.5,"title":"Capítulo 4.5",
            "created_at":1767225600}]}
            """.trimIndent()
        val chapter = OlympusResponseParser.chapters(body).single()
        assertEquals("123", chapter.id)
        assertEquals(4.5, chapter.number!!, 0.0)
        assertEquals(1767225600000L, chapter.publishedAt)
    }

    @Test
    fun `forma no reconocible falla en voz alta`() {
        try {
            OlympusResponseParser.pagedSummaries("""{"sorpresa":true}""", 1)
            fail("debió lanzar ApiException.Parse")
        } catch (expected: ApiException.Parse) {
            // esperado: sin cuerpos reales no se devuelve vacío silencioso
        }
    }
}
