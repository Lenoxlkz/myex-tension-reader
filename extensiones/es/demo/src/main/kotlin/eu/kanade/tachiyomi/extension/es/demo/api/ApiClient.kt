package eu.kanade.tachiyomi.extension.es.demo.api

import eu.kanade.tachiyomi.extension.es.demo.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.demo.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.demo.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PageDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.demo.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.demo.dto.RankingDto
import eu.kanade.tachiyomi.extension.es.demo.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.demo.dto.TrendingDto
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Cliente API separado de la Source: endpoints, headers, paginación,
 * errores tipados, reintentos con límite y rate limit básico.
 *
 * Los endpoints son de ejemplo: sustitúyelos por los reales mapeados del
 * sitio (HAR saneado, ver docs/HAR.md).
 */
class ApiClient(
    private val baseUrl: String,
    private val http: OkHttpClient = OkHttpClient(),
    private val session: SessionProvider = NoSession,
    private val minIntervalMs: Long = 350,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

    @Volatile private var lastRequestAt = 0L

    suspend fun popular(page: Int): PopularDto = get("/api/popular", mapOf("page" to page.toString()))

    suspend fun latest(page: Int): LatestDto = get("/api/latest", mapOf("page" to page.toString()))

    suspend fun ranking(
        page: Int,
        period: String = "week",
    ): RankingDto = get("/api/ranking", mapOf("page" to page.toString(), "period" to period))

    suspend fun trending(page: Int): TrendingDto = get("/api/trending", mapOf("page" to page.toString()))

    suspend fun search(
        page: Int,
        query: String,
        filters: Map<String, String> = emptyMap(),
    ): SearchDto = get("/api/search", mapOf("page" to page.toString(), "q" to query) + filters)

    /**
     * Buscador predictivo/instantáneo del sitio (autocompletado de su
     * cabecera). Muchos sitios sin endpoint de búsqueda sí tienen este:
     * captura en el HAR lo que pide el buscador en vivo al escribir.
     * Ajusta ruta y parámetro (`q`, `query`, `term`, `keyword`...) al real.
     */
    suspend fun predictiveSearch(query: String): PredictiveSearchDto = get("/api/search/suggest", mapOf("q" to query))

    /** FALLBACK: HTML crudo de la búsqueda web, para ScrapingFallback. */
    suspend fun searchHtml(query: String): String = executeWithRetry("/buscar", mapOf("q" to query))

    suspend fun detail(slug: String): MangaDetailDto = get("/api/manga/$slug")

    suspend fun chapters(slug: String): List<ChapterDto> = get("/api/manga/$slug/chapters")

    suspend fun pages(chapterId: String): List<PageDto> = get("/api/chapter/$chapterId/pages")

    private suspend inline fun <reified T> get(
        path: String,
        query: Map<String, String> = emptyMap(),
    ): T {
        val body = executeWithRetry(path, query)
        return try {
            json.decodeFromString<T>(body)
        } catch (e: Exception) {
            throw ApiException.Parse(e)
        }
    }

    private suspend fun executeWithRetry(
        path: String,
        query: Map<String, String>,
    ): String {
        var lastError: Exception? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                return execute(path, query)
            } catch (e: ApiException.Http) {
                if (e.code !in RETRYABLE) throw e
                lastError = e
            } catch (e: ApiException.Network) {
                lastError = e
            }
            if (attempt < MAX_ATTEMPTS - 1) delay(BACKOFF_MS shl attempt)
        }
        throw lastError ?: ApiException.Network(IOException("Sin respuesta"))
    }

    private suspend fun execute(
        path: String,
        query: Map<String, String>,
    ): String {
        throttle()
        val url =
            (baseUrl.trimEnd('/') + path)
                .toHttpUrl()
                .newBuilder()
                .apply {
                    query.forEach { (k, v) -> addQueryParameter(k, v) }
                }.build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Referer", "$baseUrl/")
                .apply { session.sessionHeaders().forEach { (k, v) -> header(k, v) } }
                .build()
        val response =
            try {
                http.newCall(request).execute()
            } catch (e: IOException) {
                throw ApiException.Network(e)
            }
        response.use {
            val body = it.body?.string().orEmpty()
            when {
                it.code == 401 -> throw ApiException.SessionRequired()
                session.isChallenge(it.code, body.take(512)) -> throw ApiException.Challenge()
                !it.isSuccessful -> throw ApiException.Http(it.code)
                else -> return body
            }
        }
    }

    private suspend fun throttle() {
        val wait = lastRequestAt + minIntervalMs - System.currentTimeMillis()
        if (wait > 0) delay(wait)
        lastRequestAt = System.currentTimeMillis()
    }

    companion object {
        const val MAX_ATTEMPTS = 3
        const val BACKOFF_MS = 600L
        val RETRYABLE = setOf(408, 429, 500, 502, 503, 504)
    }
}
