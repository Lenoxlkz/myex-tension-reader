package eu.kanade.tachiyomi.extension.es.olympus.search

import eu.kanade.tachiyomi.extension.es.olympus.ScrapingFallback
import eu.kanade.tachiyomi.extension.es.olympus.api.ApiException
import eu.kanade.tachiyomi.extension.es.olympus.api.OlympusApi
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.olympus.mapper.filtrarLocal
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSummaryOrNull

/**
 * Estrategias de búsqueda, en orden de preferencia. No todos los sitios
 * tienen endpoint clásico de búsqueda: muchos solo tienen el buscador
 * predictivo/instantáneo de su cabecera (sugerencias mientras escribes),
 * y ese JSON sirve igual como resultados.
 */
enum class SearchStrategy {
    /** 1. Endpoint API de búsqueda del sitio. */
    API,

    /** 2. Endpoint predictivo/autocompletado del buscador en vivo. */
    PREDICTIVE,

    /** 3. FALLBACK: página web de búsqueda del sitio, parseando HTML. */
    WEB_HTML,

    /**
     * 4. Último recurso: filtrar localmente sobre
     * populares/recientes/ranking/tendencia. Solo encuentra lo que esas
     * listas traigan; documentado como límite, no como búsqueda real.
     */
    LOCAL_FILTER,
}

/**
 * Orden configurable: deja solo las estrategias que Olympus tenga de
 * verdad (y refleja lo mismo en extension.json). Si no hay API de
 * búsqueda, quita API y empieza en PREDICTIVE.
 */
data class SearchConfig(
    val strategies: List<SearchStrategy> = SearchStrategy.entries,
    /** Páginas de cada lista que consulta el filtro local. */
    val localFilterPages: Int = 3,
)

/**
 * Cadena de búsqueda de `getSearchMangaList`: prueba cada estrategia en
 * orden y se queda con la primera que devuelva resultados. Un error en una
 * estrategia (404, parseo) pasa a la siguiente; sesión, desafío
 * anti-bot y esqueleto sin enchufar se propagan, porque reintentar por
 * otra vía no los resuelve.
 */
class Searcher(
    private val api: OlympusApi,
    private val config: SearchConfig = SearchConfig(),
) {
    suspend fun search(
        page: Int,
        query: String,
        filters: Map<String, String> = emptyMap(),
    ): SearchDto {
        if (query.isBlank()) return api.popular(page)
        var lastError: Exception? = null
        for (strategy in config.strategies) {
            try {
                val result =
                    when (strategy) {
                        SearchStrategy.API -> api.search(page, query, filters)
                        SearchStrategy.PREDICTIVE -> predictive(query)
                        SearchStrategy.WEB_HTML -> webHtml(query)
                        SearchStrategy.LOCAL_FILTER -> localFilter(query)
                    }
                if (result.items.isNotEmpty()) return result
            } catch (e: Exception) {
                if (e is ApiException.SessionRequired ||
                    e is ApiException.Challenge ||
                    e is ApiException.NotWired
                ) {
                    throw e
                }
                lastError = e
            }
        }
        lastError?.let { throw it }
        return SearchDto(items = emptyList(), page = page, hasNext = false)
    }

    /** Sugerencias predictivas mapeadas a resultados; sin paginación real. */
    private suspend fun predictive(query: String): SearchDto {
        val items = api.predictiveSearch(query).items.mapNotNull { it.toSummaryOrNull() }
        return SearchDto(items = items, page = 1, hasNext = false)
    }

    /** FALLBACK: HTML de la búsqueda web del sitio. */
    private suspend fun webHtml(query: String): SearchDto {
        val items = ScrapingFallback.extractSearchResults(api.searchHtml(query))
        return SearchDto(items = items, page = 1, hasNext = false)
    }

    private suspend fun localFilter(query: String): SearchDto {
        val pool = mutableListOf<MangaSummaryDto>()

        // Una lista no cableada (p. ej. tendencia sin endpoint) no debe
        // tumbar el filtro local: se salta y se filtra con el resto.
        suspend fun addOrSkip(fetch: suspend () -> SearchDto) {
            try {
                pool += fetch().items
            } catch (e: ApiException.NotWired) {
                // flujo no capturado: seguir sin esa lista
            }
        }
        for (page in 1..config.localFilterPages) {
            addOrSkip { api.popular(page) }
            addOrSkip { api.latest(page) }
            addOrSkip { api.ranking(page) }
            addOrSkip { api.trending(page) }
        }
        return SearchDto(items = filtrarLocal(pool, query), page = 1, hasNext = false)
    }
}
