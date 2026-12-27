package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

/**
 * Filtros de búsqueda; cada uno sabe traducirse a parámetros de la API.
 *
 * ENCHUFADO: los nombres de parámetro (`sort`, `status`) y sus valores son
 * placeholders. Ajústalos a los que declare el OpenAPI saneado de Olympus
 * y borra los filtros que el sitio no soporte.
 */
class SortFilter : Filter.Select<String>(
    "Orden",
    arrayOf("Relevancia", "Populares", "Recientes", "Ranking", "Tendencia"),
) {
    fun toParam(): String = arrayOf("relevance", "popular", "latest", "ranking", "trending")[state]
}

class StatusFilter : Filter.Select<String>(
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
