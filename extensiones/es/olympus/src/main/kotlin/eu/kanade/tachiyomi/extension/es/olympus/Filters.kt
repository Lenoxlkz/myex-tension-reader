package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

/**
 * Filtros de búsqueda; cada uno sabe traducirse a parámetros de la API.
 *
 * OJO: la búsqueda local sobre /api/series/list aún no aplica estos
 * filtros (la lista no trae estado/géneros; los ids viven en
 * /api/genres-statuses, sin cuerpo capturado). Quedan declarados
 * pero sin efecto hasta recapturar ese endpoint.
 */
class SortFilter :
    Filter.Select<String>(
        "Orden",
        arrayOf("Relevancia", "Populares", "Recientes", "Ranking", "Tendencia"),
    ) {
    fun toParam(): String = arrayOf("relevance", "popular", "latest", "ranking", "trending")[state]
}

class StatusFilter :
    Filter.Select<String>(
        "Estado",
        arrayOf("Todos", "En curso", "Completado", "Pausado"),
    ) {
    fun toParam(): String? = arrayOf(null, "ongoing", "completed", "hiatus")[state]
}

fun olympusFilters(): FilterList = FilterList(SortFilter(), StatusFilter())

fun FilterList.toQueryParams(): Map<String, String> = buildMap {
    filterIsInstance<SortFilter>().firstOrNull()?.let { put("sort", it.toParam()) }
    filterIsInstance<StatusFilter>().firstOrNull()?.toParam()?.let { put("status", it) }
}
