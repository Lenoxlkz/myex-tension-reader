package eu.kanade.tachiyomi.extension.es.demo

import eu.kanade.tachiyomi.extension.es.demo.api.CoverUrls
import eu.kanade.tachiyomi.extension.es.demo.api.NuxtPayload
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.demo.search.CatalogoLocal
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Patrones reales de la primera extensión (Olympus, 2026-12-27),
 * generalizados con datos ficticios: portadas contra host público,
 * payload SSR de Nuxt y búsqueda local con catálogo cacheado.
 */
class PatronesRealesTest {
    private val portadas =
        CoverUrls(
            publicBase = "https://example.com",
            mirrorHosts = listOf("espejo.example.net"),
            sizeUpgrades = listOf(Regex("^/img/(120|240)/") to "/img/360/"),
        )

    @Test
    fun `portada relativa se absolutiza en host publico y sube tamano`() {
        assertEquals(
            "https://example.com/img/360/portada.webp",
            portadas.absolutizar("/img/120/portada.webp"),
        )
        assertEquals(
            "https://example.com/img/360/portada.webp",
            portadas.absolutizar("img/240/portada.webp"),
        )
    }

    @Test
    fun `portada del espejo se reescribe y la ajena no se toca`() {
        assertEquals(
            "https://example.com/img/360/portada.webp",
            portadas.absolutizar("https://espejo.example.net/img/120/portada.webp"),
        )
        assertEquals(
            "https://example.com/img/720/portada.webp",
            portadas.absolutizar("https://example.com/img/720/portada.webp"),
        )
        assertEquals(
            "https://cdn.otro.example/c.jpg",
            portadas.absolutizar("https://cdn.otro.example/c.jpg"),
        )
        assertNull(portadas.absolutizar(null))
        assertNull(portadas.absolutizar("  "))
    }

    @Test
    fun `payload nuxt devalue se desenvuelve y se busca la rama`() {
        // Devalue crudo: índices a otros elementos + marcador reactivo.
        val html =
            """<html><script id="__NUXT_DATA__">""" +
                """[["ShallowReactive",1],{"data":2},{"slug":3,"summary":4},""" +
                """"obra-ficticia","Resumen ficticio"]</script></html>"""
        val root = NuxtPayload.root(html)
        val nodo =
            NuxtPayload.findObject(root) { obj ->
                (obj["data"] as? JsonObject)?.get("slug") != null
            }
        val data = nodo?.get("data") as JsonObject
        assertEquals("obra-ficticia", data["slug"]?.jsonPrimitive?.contentOrNull)
        assertEquals("Resumen ficticio", data["summary"]?.jsonPrimitive?.contentOrNull)
    }

    @Test
    fun `catalogo local cachea y busca sin tildes`() = runBlocking {
        var cargas = 0
        val catalogo =
            CatalogoLocal(ttlMillis = 1000L) {
                cargas++
                listOf(
                    MangaSummaryDto(id = "1", slug = "accion-total", title = "Acción total"),
                    MangaSummaryDto(id = "2", slug = "drama", title = "Drama"),
                )
            }
        assertEquals(1, catalogo.buscar("accion", nowMillis = 0L).size)
        assertEquals(1, catalogo.buscar("ACCION", nowMillis = 500L).size)
        assertEquals(1, cargas)
        catalogo.buscar("drama", nowMillis = 2000L)
        assertEquals(2, cargas)
    }
}
