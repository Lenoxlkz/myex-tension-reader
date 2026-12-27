package eu.kanade.tachiyomi.extension.es.olympus.api

import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PageDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.RankingDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.TrendingDto
import okhttp3.OkHttpClient

/**
 * Contrato de la API de Olympus, un método por flujo. La fuente y la
 * cadena de búsqueda solo conocen esta interfaz y los DTO placeholder de
 * `dto/Dtos.kt`; ningún endpoint vive aquí.
 *
 * ENCHUFADO: la implementación real es el adaptador del cliente que
 * `scripts/openapi-to-kotlin.py` genere desde el OpenAPI saneado
 * (ver GeneratedOlympusApiAdapter.kt y el README de la extensión).
 * Si un flujo no existe en Olympus, su método devuelve lista vacía
 * (o se quita la estrategia correspondiente de la cadena de búsqueda).
 */
interface OlympusApi {
    suspend fun popular(page: Int): PopularDto
    suspend fun latest(page: Int): LatestDto
    suspend fun ranking(page: Int, period: String = "total_ranking"): RankingDto
    suspend fun trending(page: Int): TrendingDto
    suspend fun search(page: Int, query: String, filters: Map<String, String> = emptyMap()): SearchDto

    /** Buscador predictivo/instantáneo (autocompletado de la cabecera). */
    suspend fun predictiveSearch(query: String): PredictiveSearchDto

    /** FALLBACK: HTML crudo de la búsqueda web, para ScrapingFallback. */
    suspend fun searchHtml(query: String): String

    /** Detalle por slug o id, según decida OlympusSource.idFromUrl. */
    suspend fun detail(id: String): MangaDetailDto

    suspend fun chapters(id: String): List<ChapterDto>
    suspend fun pages(chapterId: String): List<PageDto>
}

/**
 * Placeholder mientras no llega el OpenAPI saneado: cada flujo falla en
 * voz alta con [ApiException.NotWired] en vez de devolver datos
 * inventados o apuntar a endpoints imaginados. Recibe baseUrl y cliente
 * con la misma forma que tendrá el adaptador real, para que el cambio en
 * OlympusSource sea de una línea.
 */
class PlaceholderOlympusApi(
    @Suppress("unused") private val baseUrl: String,
    @Suppress("unused") private val http: OkHttpClient = OkHttpClient(),
    @Suppress("unused") private val session: SessionProvider = NoSession,
) : OlympusApi {
    private fun notWired(flow: String): Nothing = throw ApiException.NotWired(flow)

    override suspend fun popular(page: Int): PopularDto = notWired("populares")
    override suspend fun latest(page: Int): LatestDto = notWired("recientes")
    override suspend fun ranking(page: Int, period: String): RankingDto = notWired("ranking")
    override suspend fun trending(page: Int): TrendingDto = notWired("tendencia")
    override suspend fun search(page: Int, query: String, filters: Map<String, String>): SearchDto =
        notWired("búsqueda")

    override suspend fun predictiveSearch(query: String): PredictiveSearchDto = notWired("predictiva")
    override suspend fun searchHtml(query: String): String = notWired("búsqueda HTML")
    override suspend fun detail(id: String): MangaDetailDto = notWired("detalle")
    override suspend fun chapters(id: String): List<ChapterDto> = notWired("capítulos")
    override suspend fun pages(chapterId: String): List<PageDto> = notWired("páginas")
}
