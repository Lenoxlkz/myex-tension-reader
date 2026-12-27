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
 * Contrato de Olympus, un método por flujo. La fuente y la cadena de
 * búsqueda solo conocen esta interfaz y los DTO de `dto/Dtos.kt`;
 * ningún endpoint vive aquí. La implementación real es
 * GeneratedOlympusApiAdapter (cliente generado + payload SSR Nuxt).
 * Los flujos que no existen en el sitio (predictiva, búsqueda HTML,
 * tendencia) fallan en voz alta y su estrategia no se activa.
 */
interface OlympusApi {
    suspend fun popular(page: Int): PopularDto

    suspend fun latest(page: Int): LatestDto

    suspend fun ranking(
        page: Int,
        period: String = "total_ranking",
    ): RankingDto

    suspend fun trending(page: Int): TrendingDto

    suspend fun search(
        page: Int,
        query: String,
        filters: Map<String, String> = emptyMap(),
    ): SearchDto

    /** Buscador predictivo/instantáneo (autocompletado de la cabecera). */
    suspend fun predictiveSearch(query: String): PredictiveSearchDto

    /** HTML de búsqueda web. En Olympus no existe: sin buscador. */
    suspend fun searchHtml(query: String): String

    /** Detalle por slug (SSR /series/{type}-{slug}). */
    suspend fun detail(id: String): MangaDetailDto

    suspend fun chapters(id: String): List<ChapterDto>

    /** Páginas por ruta real del lector (/series/.../capitulo/{name}). */
    suspend fun pages(chapterUrl: String): List<PageDto>
}

/**
 * Placeholder de plantilla: cada flujo falla en voz alta con
 * [ApiException.NotWired]. Olympus ya usa el adaptador real; esto
 * queda para pruebas de la cadena y como base de extensiones nuevas.
 */
class PlaceholderOlympusApi(
    @Suppress("unused") private val baseUrl: String,
    @Suppress("unused") private val http: OkHttpClient = OkHttpClient(),
    @Suppress("unused") private val session: SessionProvider = NoSession,
) : OlympusApi {
    private fun notWired(flow: String): Nothing = throw ApiException.NotWired(flow)

    override suspend fun popular(page: Int): PopularDto = notWired("populares")

    override suspend fun latest(page: Int): LatestDto = notWired("recientes")

    override suspend fun ranking(
        page: Int,
        period: String,
    ): RankingDto = notWired("ranking")

    override suspend fun trending(page: Int): TrendingDto = notWired("tendencia")

    override suspend fun search(
        page: Int,
        query: String,
        filters: Map<String, String>,
    ): SearchDto = notWired("búsqueda")

    override suspend fun predictiveSearch(query: String): PredictiveSearchDto = notWired("predictiva")

    override suspend fun searchHtml(query: String): String = notWired("búsqueda HTML")

    override suspend fun detail(id: String): MangaDetailDto = notWired("detalle")

    override suspend fun chapters(id: String): List<ChapterDto> = notWired("capítulos")

    override suspend fun pages(chapterUrl: String): List<PageDto> = notWired("páginas")
}
