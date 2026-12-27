package eu.kanade.tachiyomi.extension.es.olympus

import eu.kanade.tachiyomi.extension.es.olympus.api.ApiException
import eu.kanade.tachiyomi.extension.es.olympus.api.OlympusApi
import eu.kanade.tachiyomi.extension.es.olympus.api.PlaceholderOlympusApi
import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PageDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.RankingDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SuggestionDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.TrendingDto
import eu.kanade.tachiyomi.extension.es.olympus.search.SearchConfig
import eu.kanade.tachiyomi.extension.es.olympus.search.Searcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cadena API -> predictiva -> HTML -> filtro local con una API falsa:
 * sin red y sin datos reales. También fija que el placeholder sin
 * enchufar falla en voz alta en vez de inventar resultados.
 */
class SearchChainTest {
    private class FakeApi(
        var onSearch: suspend () -> SearchDto = { SearchDto() },
        var onPredictive: suspend () -> PredictiveSearchDto = { PredictiveSearchDto() },
        var onHtml: suspend () -> String = { "<html><body></body></html>" },
        var onPopular: suspend () -> PopularDto = { PopularDto() },
    ) : OlympusApi {
        override suspend fun popular(page: Int): PopularDto = onPopular()

        override suspend fun latest(page: Int): LatestDto = LatestDto()

        override suspend fun ranking(
            page: Int,
            period: String,
        ): RankingDto = RankingDto()

        override suspend fun trending(page: Int): TrendingDto = TrendingDto()

        override suspend fun search(
            page: Int,
            query: String,
            filters: Map<String, String>,
        ): SearchDto = onSearch()

        override suspend fun predictiveSearch(query: String): PredictiveSearchDto = onPredictive()

        override suspend fun searchHtml(query: String): String = onHtml()

        override suspend fun detail(id: String): MangaDetailDto = MangaDetailDto(id = id, title = "Obra ficticia")

        override suspend fun chapters(id: String): List<ChapterDto> = emptyList()

        override suspend fun pages(chapterUrl: String): List<PageDto> = emptyList()
    }

    private fun summary(
        slug: String,
        title: String,
    ) = MangaSummaryDto(id = slug, slug = slug, title = title)

    @Test
    fun `api con resultados gana a la predictiva`() = runBlocking {
        val api =
            FakeApi(
                onSearch = { SearchDto(items = listOf(summary("desde-api", "Desde API"))) },
                onPredictive = {
                    PredictiveSearchDto(
                        suggestions = listOf(SuggestionDto(slug = "predictiva", title = "Predictiva")),
                    )
                },
            )
        val result = Searcher(api).search(1, "obra")
        assertEquals(listOf("desde-api"), result.items.map { it.slug })
    }

    @Test
    fun `api vacia cae a predictiva`() = runBlocking {
        val api =
            FakeApi(
                onPredictive = {
                    PredictiveSearchDto(
                        suggestions = listOf(SuggestionDto(slug = "predictiva", title = "Predictiva")),
                    )
                },
            )
        val result = Searcher(api).search(1, "obra")
        assertEquals(listOf("predictiva"), result.items.map { it.slug })
    }

    @Test
    fun `error de api y predictiva vacia caen a html`() = runBlocking {
        val api =
            FakeApi(
                onSearch = { throw ApiException.Http(404) },
                onHtml = {
                    """<html><body><a href="/manga/desde-html">Desde HTML</a></body></html>"""
                },
            )
        val result = Searcher(api).search(1, "obra")
        assertEquals(listOf("desde-html"), result.items.map { it.slug })
    }

    @Test
    fun `ultimo recurso filtra local sin tildes`() = runBlocking {
        val api =
            FakeApi(
                onPopular = {
                    PopularDto(items = listOf(summary("accion-total", "Acción total")))
                },
            )
        val searcher = Searcher(api, SearchConfig(localFilterPages = 1))
        val result = searcher.search(1, "accion")
        assertEquals(listOf("accion-total"), result.items.map { it.slug })
    }

    @Test
    fun `sesion requerida se propaga sin seguir la cadena`() = runBlocking {
        val api =
            FakeApi(
                onSearch = { throw ApiException.SessionRequired() },
                onPredictive = {
                    PredictiveSearchDto(
                        suggestions = listOf(SuggestionDto(slug = "predictiva", title = "Predictiva")),
                    )
                },
            )
        val error = runCatching { Searcher(api).search(1, "obra") }.exceptionOrNull()
        assertTrue(error is ApiException.SessionRequired)
    }

    @Test
    fun `consulta vacia devuelve populares`() = runBlocking {
        val api =
            FakeApi(
                onPopular = { PopularDto(items = listOf(summary("popular", "Popular"))) },
            )
        val result = Searcher(api).search(1, "  ")
        assertEquals(listOf("popular"), result.items.map { it.slug })
    }

    @Test
    fun `placeholder sin enchufar falla en voz alta`() = runBlocking {
        val api = PlaceholderOlympusApi("https://example.com")
        val error = runCatching { api.popular(1) }.exceptionOrNull()
        assertTrue(error is ApiException.NotWired)
        val searchError = runCatching { Searcher(api).search(1, "obra") }.exceptionOrNull()
        assertTrue(searchError is ApiException.NotWired)
    }
}
