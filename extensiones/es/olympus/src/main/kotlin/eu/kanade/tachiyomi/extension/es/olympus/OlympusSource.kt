package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.GeneratedOlympusApiAdapter
import eu.kanade.tachiyomi.extension.es.olympus.api.OlympusApi
import eu.kanade.tachiyomi.extension.es.olympus.generated.GeneratedApi
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toPage
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSChapter
import eu.kanade.tachiyomi.extension.es.olympus.mapper.toSManga
import eu.kanade.tachiyomi.extension.es.olympus.search.SearchConfig
import eu.kanade.tachiyomi.extension.es.olympus.search.SearchStrategy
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
 * ENCHUFADO con HAR v1+v2+ranking (ver README.md): populares =
 * ranking con DTO real; recientes y catálogo por API (parser puente);
 * capítulos y lista completa con DTOs reales; detalle y páginas
 * desde el payload SSR Nuxt; búsqueda local sobre la lista completa
 * porque el sitio no tiene buscador ni predictiva. publish:false
 * hasta compilar en verde y probar el APK.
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
    private val api: OlympusApi by lazy {
        GeneratedOlympusApiAdapter(GeneratedApi(baseUrl, client), baseUrl, client)
    }

    /**
     * Búsqueda: Olympus no tiene buscador ni predictiva (confirmado).
     * La estrategia API del adaptador es en realidad filtro local
     * sobre `GET /api/series/list` (catálogo completo); LOCAL_FILTER
     * sobre populares/recientes/ranking queda de respaldo si la lista
     * falla. extension.json lo refleja como LOCAL_FILTER.
     */
    private val searcher by lazy {
        Searcher(
            api,
            SearchConfig(
                strategies = listOf(SearchStrategy.API, SearchStrategy.LOCAL_FILTER),
            ),
        )
    }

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

    override suspend fun getSearchMangaList(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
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
                api.detail(slugFromUrl(manga.url)).toSManga()
            } else {
                manga
            }
        },
        chapters = {
            if (fetchChapters) {
                api.chapters(slugFromUrl(manga.url)).map { it.toSChapter() }
            } else {
                chapters
            }
        },
    )

    override suspend fun getPageList(chapter: SChapter): List<Page> = api.pages(chapter.url).map { it.toPage() }

    companion object {
        /**
         * Slug desde la ruta real `/series/{type}-{slug}` que
         * construyen los mapeadores (quita el prefijo comic-/novel-).
         * Es el único sitio que decide esta extracción.
         */
        fun slugFromUrl(url: String): String {
            val segment =
                url
                    .substringBefore('?')
                    .substringBefore('#')
                    .trimEnd('/')
                    .substringAfterLast('/')
            return segment.removePrefix("comic-").removePrefix("novel-")
        }
    }
}
