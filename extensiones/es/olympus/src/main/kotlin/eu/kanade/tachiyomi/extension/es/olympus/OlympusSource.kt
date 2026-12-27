package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.OlympusApi
import eu.kanade.tachiyomi.extension.es.olympus.api.PlaceholderOlympusApi
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toPage
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSChapter
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSManga
import eu.kanade.tachiyomi.extension.es.olympus.search.SearchConfig
import eu.kanade.tachiyomi.extension.es.olympus.search.Searcher
import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.annotation.Source
import keiyoushi.source.KeiSource
import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.source.model.SMangaUpdate
import kotlinx.serialization.json.JsonElement

/**
 * Olympus (es) sobre KeiSource: fuente delgada que delega en [OlympusApi]
 * y mapea DTOs. No parsea HTML ni conoce endpoints.
 *
 * ESQUELETO: aún no hay OpenAPI saneado de Olympus, así que la API es
 * [PlaceholderOlympusApi], que falla en voz alta en vez de inventar datos.
 * Al enchufar (ver README.md de esta carpeta) se cambia solo la línea de
 * `api` por el adaptador del cliente generado:
 * `GeneratedOlympusApiAdapter(GeneratedApi(baseUrl, client))`.
 *
 * Firmas contra keiyoushi/extensions-source (pin en docs/COMPILACION.md):
 * getPopularMangaList, getLatestMangaList, getSearchMangaList,
 * getMangaUpdate y getPageList son los métodos obligatorios; los modelos
 * son keiyoushi.source.model.* (no los de extensions-lib).
 *
 * `name`, `lang` y `baseUrl` NO se declaran aquí: los genera el DSL
 * `keiyoushi { source { ... } }` del build.gradle.kts que produce
 * scripts/sync-keiyoushi.py al sincronizar dentro del monorepo
 * (declarar `lang` en la clase es un error fatal de KSP). Por eso la
 * clase es abstracta y lleva @Source: el codegen crea la subclase
 * concreta con esos valores, tomados de extension.json.
 */
@Source
abstract class OlympusSource : KeiSource() {

    // ENCHUFADO: sustituir PlaceholderOlympusApi por el adaptador del
    // cliente que genere openapi-to-kotlin.py (ver README.md, paso 3).
    private val api: OlympusApi by lazy { PlaceholderOlympusApi(baseUrl, client) }

    /**
     * Cadena de búsqueda: API -> predictiva -> HTML -> filtro local.
     * Al enchufar, deja en SearchConfig solo las estrategias que Olympus
     * tenga de verdad y refleja lo mismo en extension.json.
     */
    private val searcher by lazy { Searcher(api, SearchConfig()) }

    override suspend fun getPopularMangaList(page: Int): MangasPage {
        val dto = api.popular(page)
        return MangasPage(dto.items.map { it.toSManga() }, dto.hasNext)
    }

    override suspend fun getLatestMangaList(page: Int): MangasPage {
        val dto = api.latest(page)
        return MangasPage(dto.items.map { it.toSManga() }, dto.hasNext)
    }

    /** Ranking y tendencia: listas propias, expuestas vía filtro de orden. */
    suspend fun getRanking(page: Int): MangasPage {
        val dto = api.ranking(page)
        return MangasPage(dto.items.map { it.toSManga() }, dto.hasNext)
    }

    suspend fun getTrending(page: Int): MangasPage {
        val dto = api.trending(page)
        return MangasPage(dto.items.map { it.toSManga() }, dto.hasNext)
    }

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        val dto = searcher.search(page, query, filters.toQueryParams())
        return MangasPage(dto.items.map { it.toSManga() }, dto.hasNext)
    }

    override fun getFilterList(data: JsonElement?): FilterList = olympusFilters()

    /**
     * Detalle y capítulos como flujos separados: solo se pide lo que cada
     * bandera solicita. Si el OpenAPI trae ambos en la misma respuesta, el
     * adaptador puede cachearla o este método puede devolver
     * SMangaUpdate(manga, capitulos) de una vez.
     */
    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate = SMangaUpdate(
        manga = {
            if (fetchDetails) {
                api.detail(idFromUrl(manga.url)).toSManga()
            } else {
                manga
            }
        },
        chapters = {
            if (fetchChapters) {
                api.chapters(idFromUrl(manga.url)).map { it.toSChapter() }
            } else {
                chapters
            }
        },
    )

    override suspend fun getPageList(chapter: SChapter): List<Page> =
        api.pages(idFromUrl(chapter.url)).map { it.toPage() }

    companion object {
        /**
         * Identificador que espera la API, extraído de la URL que
         * construyen los mapeadores (hoy `/manga/<slug>` y
         * `/chapter/<id>`). ENCHUFADO: si Olympus pide id numérico en vez
         * de slug, guarda ese id en la URL del mapeador o cambia esta
         * extracción; es el único sitio que lo decide.
         */
        fun idFromUrl(url: String): String =
            url.substringAfterLast('/').substringBefore('?').substringBefore('#')
    }
}
