package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.coverUrlAbsoluta
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSManga
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Portadas rotas en Mihon (2026-12-27): el espejo zonaolympus
 * responde 403 sin sesión; la misma ruta en olympusxyz.com da 200.
 * Todos los flujos (populares/recientes/búsqueda vía resumen,
 * detalle) deben dar thumbnailUrl absoluta en olympusxyz.com.
 */
class CoverUrlTest {
    @Test
    fun `cover relativa de lista se absolutiza en olympusxyz a 360`() {
        assertEquals(
            "https://olympusxyz.com/img/360/portada.webp",
            coverUrlAbsoluta("/img/120/portada.webp"),
        )
    }

    @Test
    fun `cover de detalle 240 sube a 360 sin doble slash`() {
        assertEquals(
            "https://olympusxyz.com/img/360/portada.webp",
            coverUrlAbsoluta("img/240/portada.webp"),
        )
    }

    @Test
    fun `url absoluta del espejo se reescribe a olympusxyz`() {
        assertEquals(
            "https://olympusxyz.com/img/360/portada.webp",
            coverUrlAbsoluta("https://zonaolympus.unlimitedcalculators.com/img/120/portada.webp"),
        )
    }

    @Test
    fun `url absoluta de olympusxyz conserva tamano grande`() {
        assertEquals(
            "https://olympusxyz.com/img/720/portada.webp",
            coverUrlAbsoluta("https://olympusxyz.com/img/720/portada.webp"),
        )
    }

    @Test
    fun `cover vacia o nula da null y otra absoluta no se toca`() {
        assertNull(coverUrlAbsoluta(null))
        assertNull(coverUrlAbsoluta("  "))
        assertEquals("https://example.com/c.jpg", coverUrlAbsoluta("https://example.com/c.jpg"))
    }

    @Test
    fun `thumbnailUrl de resumen y detalle queda absoluta`() {
        val resumen =
            MangaSummaryDto(
                id = "1",
                slug = "obra",
                title = "Obra",
                coverUrl = coverUrlAbsoluta("/img/120/portada.webp"),
            )
        assertEquals("https://olympusxyz.com/img/360/portada.webp", resumen.toSManga().thumbnailUrl)
        val detalle =
            MangaDetailDto(
                id = "1",
                slug = "obra",
                title = "Obra",
                coverUrl = coverUrlAbsoluta("/img/240/portada.webp"),
            )
        assertEquals("https://olympusxyz.com/img/360/portada.webp", detalle.toSManga().thumbnailUrl)
    }
}
