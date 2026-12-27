package eu.kanade.tachiyomi.extension.es.demo.search

import eu.kanade.tachiyomi.extension.es.demo.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.demo.mapper.filtrarLocal

/**
 * Búsqueda local sobre el catálogo completo, patrón aprendido en la
 * primera extensión real (Olympus, 2026-12-27): hay sitios sin
 * buscador ni predictiva (van de la mano: si no hay uno, no hay el
 * otro), pero con un endpoint que lista todo el catálogo en una sola
 * respuesta liviana (id, título, slug, portada). En ese caso la
 * búsqueda ES el filtro local sin tildes sobre esa lista, no un
 * último recurso sobre populares/recientes.
 *
 * La lista se cachea en memoria con TTL para no pedirla en cada
 * tecla; el loader es el endpoint real de cada sitio. Documentar en
 * la extensión que la búsqueda es local y qué campos trae la lista
 * (sin géneros ni estado, los filtros sobre eso no pueden funcionar).
 * Ver docs/PATRONES.md y docs/BUSQUEDA.md.
 */
class CatalogoLocal(
    private val ttlMillis: Long = 10 * 60 * 1000L,
    private val loader: suspend () -> List<MangaSummaryDto>,
) {
    private var cache: List<MangaSummaryDto>? = null
    private var cargadoEn: Long = 0L

    /** Catálogo completo, desde caché si sigue vigente. */
    suspend fun catalogo(nowMillis: Long = System.currentTimeMillis()): List<MangaSummaryDto> {
        val vigente = cache
        if (vigente != null && nowMillis - cargadoEn < ttlMillis) return vigente
        val fresco = loader()
        cache = fresco
        cargadoEn = nowMillis
        return fresco
    }

    /** Búsqueda por título sin tildes sobre el catálogo cacheado. */
    suspend fun buscar(
        query: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<MangaSummaryDto> = filtrarLocal(catalogo(nowMillis), query)
}
