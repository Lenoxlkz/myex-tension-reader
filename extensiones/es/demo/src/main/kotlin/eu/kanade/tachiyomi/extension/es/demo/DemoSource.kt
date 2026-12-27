package eu.kanade.tachiyomi.extension.es.demo

import eu.kanade.tachiyomi.extension.es.demo.api.ApiClient
import eu.kanade.tachiyomi.extension.es.demo.mapper.toPage
import eu.kanade.tachiyomi.extension.es.demo.mapper.toSChapter
import eu.kanade.tachiyomi.extension.es.demo.mapper.toSManga
import eu.kanade.tachiyomi.extension.es.demo.search.SearchConfig
import eu.kanade.tachiyomi.extension.es.demo.search.Searcher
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
 * Source delgada sobre KeiSource: delega en ApiClient y mapea DTOs.
 * No parsea HTML ni conoce endpoints.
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
 * concreta `keiyoushi.source.Generated` con esos valores.
 *
 * La demo no apunta a ningún sitio real: los endpoints son ficticios.
 */
@Source
abstract class DemoSource : KeiSource() {
    private val api by lazy { ApiClient(baseUrl, client) }

    /**
     * Cadena de búsqueda configurable: API -> predictivo -> HTML -> filtro
     * local. Deja solo las estrategias que el sitio real tenga
     * (ver search/Search.kt y docs/BUSQUEDA.md).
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

    override suspend fun getSearchMangaList(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
        val dto = searcher.search(page, query, filters.toQueryParams())
        return MangasPage(dto.items.map { it.toSManga() }, dto.hasNext)
    }

    override fun getFilterList(data: JsonElement?): FilterList = demoFilters()

    /**
     * Detalle y capítulos viven en endpoints separados, así que solo se
     * pide lo que cada bandera solicita. Si un sitio los trae en la misma
     * respuesta, se devuelve SMangaUpdate(manga, capitulos) de una vez.
     */
    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate = SMangaUpdate(
        manga = {
            if (fetchDetails) {
                api.detail(manga.url.substringAfterLast('/')).toSManga()
            } else {
                manga
            }
        },
        chapters = {
            if (fetchChapters) {
                api.chapters(manga.url.substringAfterLast('/')).map { it.toSChapter() }
            } else {
                chapters
            }
        },
    )

    override suspend fun getPageList(chapter: SChapter): List<Page> = api.pages(chapter.url.substringAfterLast('/')).map { it.toPage() }
}
