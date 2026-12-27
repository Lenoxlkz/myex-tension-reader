package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.GeneratedOlympusApiAdapter
import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Compatibilidad con la biblioteca heredada de Keiyoushi: esa
 * extensión guardaba manga.url como id numérico y chapter.url
 * como `mangaId/chapterId`. Sin resolver id->slug, capítulos y
 * detalle pedían `/api/series/1612/chapters` y el sitio da 404.
 */
class LegacyCompatTest {
    private val catalogo =
        listOf(
            MangaSummaryDto(id = "1612", slug = "el-legendario-prodigio", title = "Obra"),
            MangaSummaryDto(id = "86", slug = "hijo-menor", title = "Otra"),
        )

    @Test
    fun `id numerico heredado resuelve a slug`() {
        assertEquals("el-legendario-prodigio", GeneratedOlympusApiAdapter.slugFor("1612", catalogo))
        assertEquals("hijo-menor", GeneratedOlympusApiAdapter.slugFor("86", catalogo))
    }

    @Test
    fun `slug propio y desconocido pasan tal cual`() {
        assertEquals("el-legendario-prodigio", GeneratedOlympusApiAdapter.slugFor("el-legendario-prodigio", catalogo))
        assertEquals("9999", GeneratedOlympusApiAdapter.slugFor("9999", catalogo))
    }

    @Test
    fun `url de capitulo heredada se reconoce`() {
        assertEquals("1612" to "54321", GeneratedOlympusApiAdapter.legacyChapterIds("1612/54321"))
        assertNull(GeneratedOlympusApiAdapter.legacyChapterIds("/series/comic-obra/capitulo/12"))
    }

    @Test
    fun `capitulo nuevo usa url heredada para reconectar biblioteca`() {
        val chapter =
            ChapterDto(
                id = "54321",
                name = "12",
                seriesSlug = "el-legendario-prodigio",
                seriesId = "1612",
            ).toSChapter()
        assertEquals("1612/54321", chapter.url)
    }
}
