package eu.kanade.tachiyomi.extension.es.demo

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

/** Filtros de búsqueda; cada uno sabe traducirse a parámetros de la API. */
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

fun demoFilters(): FilterList = FilterList(SortFilter(), StatusFilter())

fun FilterList.toQueryParams(): Map<String, String> = buildMap {
    filterIsInstance<SortFilter>().firstOrNull()?.let { put("sort", it.toParam()) }
    filterIsInstance<StatusFilter>().firstOrNull()?.toParam()?.let { put("status", it) }
}
