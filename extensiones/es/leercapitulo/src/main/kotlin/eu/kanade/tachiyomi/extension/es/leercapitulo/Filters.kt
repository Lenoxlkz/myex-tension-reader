package eu.kanade.tachiyomi.extension.es.leercapitulo

import eu.kanade.tachiyomi.source.model.Filter

/** Filtros del catálogo /manga/ según los selects reales del HAR 2026-12-27. */
abstract class UriPartFilter(
    name: String,
    private val vals: Array<Pair<String, String>>,
) : Filter.Select<String>(name, vals.map { it.second }.toTypedArray()) {
    fun toUriPart(): String = vals[state].first
}

class GenreFilter : UriPartFilter("Género", generos)

class ThemeFilter : UriPartFilter("Temática", tematicas)

class TypeFilter : UriPartFilter("Tipo", tipos)

class StatusFilter : UriPartFilter("Estado", estados)

class SortFilter : UriPartFilter("Orden", ordenes)

private val generos =
    arrayOf(
        "" to "Todos",
        "action" to "Action",
        "adventure" to "Adventure",
        "boys-love" to "Boys' Love",
        "comedy" to "Comedy",
        "crime" to "Crime",
        "drama" to "Drama",
        "fantasy" to "Fantasy",
        "girls-love" to "Girls' Love",
        "historical" to "Historical",
        "horror" to "Horror",
        "isekai" to "Isekai",
        "magical-girls" to "Magical Girls",
        "mecha" to "Mecha",
        "medical" to "Medical",
        "mystery" to "Mystery",
        "philosophical" to "Philosophical",
        "psychological" to "Psychological",
        "romance" to "Romance",
        "sci-fi" to "Sci-Fi",
        "slice-of-life" to "Slice of Life",
        "sports" to "Sports",
        "superhero" to "Superhero",
        "thriller" to "Thriller",
        "tragedy" to "Tragedy",
        "wuxia" to "Wuxia",
        "seinen" to "Seinen",
        "shounen" to "Shounen",
        "ecchi" to "Ecchi",
        "shoujo" to "Shoujo",
        "mature" to "Mature",
        "adult" to "Adult",
        "shounen-ai" to "Shounen Ai",
        "gender-bender" to "Gender Bender",
        "shotacon" to "Shotacon",
        "josei" to "Josei",
        "yaoi" to "Yaoi",
        "smut" to "Smut",
        "ciberpunk" to "Ciberpunk",
        "vida-escolar" to "Vida Escolar",
        "realidad-virtual" to "Realidad Virtual",
        "fantasia" to "Fantasia",
        "comedia" to "Comedia",
        "recuentos-de-la-vida" to "Recuentos de la vida",
        "yuri" to "Yuri",
        "sobrenatural" to "Sobrenatural",
        "magia" to "Magia",
        "tragedia" to "Tragedia",
        "historia" to "Historia",
        "guerra" to "Guerra",
        "misterio" to "Misterio",
        "policiaco" to "Policiaco",
        "artes-marciales" to "Artes Marciales",
        "gore" to "Gore",
        "superpoderes" to "Superpoderes",
        "familia" to "Familia",
        "aventura" to "Aventura",
        "supervivencia" to "Supervivencia",
        "demonios" to "Demonios",
        "realidad" to "Realidad",
        "telenovela" to "Telenovela",
        "crimen" to "Crimen",
        "parodia" to "Parodia",
        "deporte" to "Deporte",
        "traps" to "Traps",
        "militar" to "Militar",
        "musica" to "Musica",
        "vampiros" to "Vampiros",
        "extranjero" to "Extranjero",
        "oeste" to "Oeste",
        "shoujo-ai" to "Shoujo Ai",
        "doujinshi" to "Doujinshi",
        "psicologico" to "Psicológico",
        "accion" to "Acción",
        "ciencia-ficcion" to "Ciencia Ficción",
        "genero-bender" to "Género Bender",
        "apocaliptico" to "Apocalíptico",
        "reencarnacion" to "Reencarnación",
        "ninos" to "Niños",
        "lolicon" to "Lolicon",
        "hentai" to "Hentai",
        "animacion" to "Animación",
    )

private val tematicas =
    arrayOf(
        "" to "Todos",
        "aliens" to "Aliens",
        "animals" to "Animals",
        "cooking" to "Cooking",
        "cross-dressing" to "Cross-dressing",
        "delinquents" to "Delinquents",
        "demons" to "Demons",
        "genderswap" to "Genderswap",
        "ghosts" to "Ghosts",
        "gyaru" to "Gyaru",
        "harem" to "Harem",
        "incest" to "Incest",
        "loli" to "Loli",
        "mafia" to "Mafia",
        "magic" to "Magic",
        "martial-arts" to "Martial Arts",
        "military" to "Military",
        "monster-girls" to "Monster Girls",
        "monsters" to "Monsters",
        "music" to "Music",
        "ninja" to "Ninja",
        "office-workers" to "Office Workers",
        "police" to "Police",
        "post-apocalyptic" to "Post-Apocalyptic",
        "reincarnation" to "Reincarnation",
        "reverse-harem" to "Reverse Harem",
        "samurai" to "Samurai",
        "school-life" to "School Life",
        "shota" to "Shota",
        "supernatural" to "Supernatural",
        "survival" to "Survival",
        "time-travel" to "Time Travel",
        "traditional-games" to "Traditional Games",
        "vampires" to "Vampires",
        "video-games" to "Video Games",
        "villainess" to "Villainess",
        "virtual-reality" to "Virtual Reality",
        "zombies" to "Zombies",
    )

private val tipos =
    arrayOf(
        "" to "Todos",
        "manga" to "Manga",
        "manhwa" to "Manhwa",
        "manhua" to "Manhua",
        "comic" to "Comic",
    )

private val estados =
    arrayOf(
        "" to "Todos",
        "completed" to "Completed",
        "ongoing" to "Ongoing",
        "paused" to "Paused",
        "cancelled" to "Cancelled",
    )

private val ordenes =
    arrayOf(
        "" to "Relevancia",
        "az" to "A - Z",
        "za" to "Z - A",
    )
