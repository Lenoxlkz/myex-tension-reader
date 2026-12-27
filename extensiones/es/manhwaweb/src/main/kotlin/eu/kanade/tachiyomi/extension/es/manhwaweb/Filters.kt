package eu.kanade.tachiyomi.extension.es.manhwaweb

import eu.kanade.tachiyomi.source.model.Filter

/** Filtros de la biblioteca, parámetros reales capturados en el HAR. */
class UriPartFilter(
    displayName: String,
    private val vals: Array<Pair<String, String>>,
) : Filter.Select<String>(displayName, vals.map { it.first }.toTypedArray()) {
    fun toUriPart(): String = vals[state].second
}

fun typeFilter() = UriPartFilter(
    "Tipo",
    arrayOf(
        "Ver todo" to "",
        "Manhwa" to "manhwa",
        "Manga" to "manga",
        "Manhua" to "manhua",
    ),
)

fun demographyFilter() = UriPartFilter(
    "Demografía",
    arrayOf(
        "Ver todo" to "",
        "Seinen" to "seinen",
        "Shonen" to "shonen",
        "Josei" to "josei",
        "Shojo" to "shojo",
    ),
)

fun statusFilter() = UriPartFilter(
    "Estado",
    arrayOf(
        "Ver todo" to "",
        "Publicándose" to "publicandose",
        "Finalizado" to "finalizado",
    ),
)

fun eroticFilter() = UriPartFilter(
    "Erótico",
    arrayOf(
        "Ver todo" to "",
        "Sí" to "si",
        "No" to "no",
    ),
)

class Genre(
    title: String,
    val id: Int,
) : Filter.CheckBox(title)

class GenreFilter(
    title: String,
    genres: List<Genre>,
) : Filter.Group<Genre>(title, genres)

/** Ids de género del sitio, verificados en detalle y biblioteca. */
fun genres(): List<Genre> = listOf(
    Genre("Acción", 3),
    Genre("Aventura", 29),
    Genre("Comedia", 18),
    Genre("Drama", 1),
    Genre("Recuentos de la vida", 42),
    Genre("Romance", 2),
    Genre("Venganza", 5),
    Genre("Harem", 6),
    Genre("Fantasía", 23),
    Genre("Sobrenatural", 31),
    Genre("Tragedia", 25),
    Genre("Psicológico", 43),
    Genre("Horror", 32),
    Genre("Thriller", 44),
    Genre("Historias cortas", 28),
    Genre("Ecchi", 30),
    Genre("Gore", 34),
    Genre("Girls love", 27),
    Genre("Boys love", 45),
    Genre("Reencarnación", 41),
    Genre("Sistema de niveles", 37),
    Genre("Ciencia ficción", 33),
    Genre("Apocalíptico", 38),
    Genre("Artes Marciales", 39),
    Genre("Superpoderes", 40),
    Genre("Cultivación", 35),
    Genre("Milf", 8),
)

class SortProperty(
    val name: String,
    val value: String,
) {
    override fun toString(): String = name
}

class SortByFilter(
    title: String,
    private val properties: List<SortProperty>,
) : Filter.Sort(
        title,
        properties.map { it.name }.toTypedArray(),
        Selection(0, ascending = false),
    ) {
    val selected: String
        get() = properties[state!!.index].value
}

fun sortFilter() = SortByFilter(
    "Ordenar por",
    listOf(
        SortProperty("Popularidad", "popularidad"),
        SortProperty("Alfabético", "alfabetico"),
        SortProperty("Creación", "creacion"),
        SortProperty("Num. Capítulos", "num_chapter"),
    ),
)
