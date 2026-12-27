package eu.kanade.tachiyomi.extension.es.olympus.api

import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.OlympusRankingsResponseDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PageDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PagedDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.RankingDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.TrendingDto
import eu.kanade.tachiyomi.extension.es.olympus.generated.GeneratedApi
import eu.kanade.tachiyomi.extension.es.olympus.mapper.filtrarLocal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Adaptador de Olympus sobre el cliente generado (`generated/`, desde
 * `openapi.json` saneado: HAR v2 con cuerpos + paths v1 sin cuerpos)
 * y el payload SSR Nuxt. Sin credenciales en código: las cookies de
 * los HAR se ignoraron, no se usaron y se limpiaron.
 *
 * Cableado con evidencia (HAR v1 peticiones + v2 cuerpos):
 * - populares = ranking: `GET /api/rankings?period=total_ranking`
 *   (Abraham: ranking y populares son la misma página/endpoint;
 *   `monthly_ranking` es el otro periodo). DTO real desde los
 *   cuerpos del HAR inicio→ranking (paginación en la raíz).
 * - recientes: `GET /api/new-chapters?page` (sin cuerpo v2, puente).
 * - catálogo: `GET /api/series?...` vía [catalog] (sin cuerpo v2).
 * - capítulos: `GET /api/series/{slug}/chapters` con DTO real
 *   `data[]/meta{current_page,last_page,...}`; pagina por meta.
 * - detalle: SSR `GET /series/{type}-{slug}`, payload devalue
 *   `__NUXT_DATA__` (no existe API de detalle).
 * - páginas: SSR `GET /series/{type}-{slug}/capitulo/{name}`,
 *   `chapter.pages` URLs absolutas tal cual.
 * - búsqueda: el sitio NO tiene buscador ni predictiva (confirmado
 *   por Abraham). Diseño: `GET /api/series/list` (catálogo completo,
 *   DTO real) + filtro local por texto, cacheado en memoria.
 *
 * No existe en el sitio (no es falta de captura): búsqueda API,
 * predictiva, búsqueda HTML y tendencia como lista propia.
 */
class GeneratedOlympusApiAdapter(
    private val generated: GeneratedApi,
    private val baseUrl: String,
    private val http: OkHttpClient = OkHttpClient(),
    @Suppress("unused") private val session: SessionProvider = NoSession,
    private val chapterType: String = "comic",
) : OlympusApi {
    @Volatile
    private var seriesListCache: List<MangaSummaryDto>? = null

    override suspend fun popular(page: Int): PopularDto = ranking(page, PERIOD_TOTAL)

    override suspend fun latest(page: Int): LatestDto = absolve(OlympusResponseParser.pagedSummaries(generated.getRecientesNewChapters(page), page))

    override suspend fun ranking(
        page: Int,
        period: String,
    ): RankingDto {
        val periodApi =
            when (period.lowercase()) {
                "total", PERIOD_TOTAL -> PERIOD_TOTAL
                "monthly", "month", PERIOD_MONTHLY -> PERIOD_MONTHLY
                else -> throw ApiException.NotWired(
                    "ranking period=$period (solo capturados: $PERIOD_TOTAL, $PERIOD_MONTHLY)",
                )
            }
        return OlympusRankingsParser.parse(generated.getRankingRankings(page, periodApi))
    }

    /** Sin lista propia en el sitio: no se disfraza el ranking mensual. */
    override suspend fun trending(page: Int): TrendingDto = throw ApiException.NotWired("tendencia (no existe como lista propia en Olympus)")

    /**
     * Catálogo capturado en v1: `GET /api/series` con filtros por id.
     * genres/status son ids de `GET /api/genres-statuses` (sin cuerpo
     * capturado: aún no se ofrecen como filtros con nombre).
     */
    suspend fun catalog(
        page: Int,
        direction: String = "asc",
        type: String = "comic",
        genres: Int? = null,
        status: Int? = null,
    ): PagedDto<MangaSummaryDto> = absolve(
        OlympusResponseParser.pagedSummaries(
            generated.getSeries(direction, page, type, genres, status),
            page,
        ),
    )

    /**
     * Búsqueda = catálogo completo + filtro local. Sin paginación del
     * sitio: se devuelve todo lo que coincide en la primera página.
     * Solo cómics (el lector de novelas no está capturado).
     */
    override suspend fun search(
        page: Int,
        query: String,
        filters: Map<String, String>,
    ): SearchDto {
        if (page > 1) return SearchDto(items = emptyList(), page = page, hasNext = false)
        return SearchDto(items = filtrarLocal(seriesList(), query), page = 1, hasNext = false)
    }

    /** Catálogo completo cacheado: búsqueda local y mapa id<->slug. */
    private suspend fun seriesList(): List<MangaSummaryDto> =
        seriesListCache ?: generated
            .getDetalleSeriesList()
            .data
            .filter { it.type == "comic" }
            .map { item ->
                MangaSummaryDto(
                    id = item.id.toString(),
                    slug = item.slug,
                    title = item.name,
                    coverUrl = absolute(item.cover),
                    type = item.type,
                )
            }.also { seriesListCache = it }

    /**
     * Compatibilidad con la biblioteca heredada de Keiyoushi: esa
     * extensión guardaba `manga.url` como id numérico ("1612"), no
     * como ruta con slug. Los endpoints de capítulos/detalle piden
     * slug, así que un id numérico se resuelve con el catálogo
     * completo ya capturado (`GET /api/series/list`).
     */
    private suspend fun resolveSlug(idOrSlug: String): String {
        if (!idOrSlug.all { it.isDigit() }) return idOrSlug
        return slugFor(idOrSlug, seriesList())
    }

    private suspend fun resolveSeriesId(slug: String): String? =
        runCatching { seriesList().firstOrNull { it.slug == slug }?.id }.getOrNull()

    override suspend fun predictiveSearch(query: String): PredictiveSearchDto = throw ApiException.NotWired("predictiva (no existe en Olympus: sin buscador)")

    override suspend fun searchHtml(query: String): String = throw ApiException.NotWired("búsqueda HTML (no existe en Olympus: sin buscador)")

    /**
     * Detalle SSR. [id] es el slug; el tipo se asume el de capítulos
     * (`comic`) porque la ruta real es `/series/{type}-{slug}` y las
     * listas sin tipo capturado son de cómics. Si el payload trae otro
     * tipo, manda el payload.
     */
    override suspend fun detail(id: String): MangaDetailDto {
        val payload = NuxtPayload.seriesDetail(fetchHtml("/series/$chapterType-${resolveSlug(id)}"))
        return MangaDetailDto(
            id = payload.id.toString(),
            slug = payload.slug,
            title = payload.name,
            coverUrl = absolute(payload.cover),
            // team = scanlation, no autor/artista: no se mapea a crédito.
            description = payload.summary?.trim()?.ifBlank { null },
            status = payload.status?.name,
            genres = payload.genres.map { it.name.trim() }.filter { it.isNotEmpty() },
            type = payload.type,
        )
    }

    /** Capítulos con DTO real, paginando por `meta.last_page`. */
    override suspend fun chapters(id: String): List<ChapterDto> {
        val slug = resolveSlug(id)
        val seriesId = if (id.all { it.isDigit() }) id else resolveSeriesId(slug)
        val all = mutableListOf<ChapterDto>()
        var page = 1
        while (page <= MAX_CHAPTER_PAGES) {
            val response = generated.getCapitulosSeriesChapters(slug, "desc", page, chapterType)
            all +=
                response.data.map { item ->
                    ChapterDto(
                        id = item.id.toString(),
                        number = item.name.toDoubleOrNull(),
                        publishedAt = parseIsoMillis(item.publishedAt),
                        name = item.name,
                        seriesSlug = slug,
                        seriesId = seriesId,
                        seriesType = chapterType,
                    )
                }
            if (response.meta.currentPage >= response.meta.lastPage) break
            page = response.meta.currentPage + 1
        }
        return all.distinctBy { it.id }
    }

    /** Páginas desde el payload SSR del lector; [chapterUrl] es la ruta real. */
    override suspend fun pages(chapterUrl: String): List<PageDto> {
        val path = resolveReaderPath(chapterUrl.substringBefore('?').substringBefore('#'))
        val reader = NuxtPayload.reader(fetchHtml(path))
        if (reader.chapter.pages.isEmpty()) {
            throw ApiException.Parse(IllegalStateException("lector sin páginas en $path"))
        }
        return reader.chapter.pages.mapIndexed { index, url -> PageDto(index, url) }
    }

    /**
     * Ruta del lector desde la URL guardada. Formatos:
     * - nuestra: `/series/comic-{slug}/capitulo/{name}` (tal cual).
     * - heredada Keiyoushi: `{mangaId}/{chapterId}` numéricos; se
     *   resuelve slug por catálogo y nombre del capítulo por la
     *   lista de capítulos ya capturada.
     * - heredada web: `/capitulo/{chapterId}/comic-{slug}`.
     */
    private suspend fun resolveReaderPath(path: String): String {
        val legacy = LEGACY_CHAPTER_URL.matchEntire(path.trim('/'))
        if (legacy != null) {
            val (mangaId, chapterId) = legacy.destructured
            val slug = resolveSlug(mangaId)
            return readerPath(slug, chapterId)
        }
        val web = WEB_CHAPTER_URL.matchEntire(path.trim('/'))
        if (web != null) {
            val (chapterId, slug) = web.destructured
            return readerPath(slug, chapterId)
        }
        return path
    }

    private suspend fun readerPath(
        slug: String,
        chapterId: String,
    ): String {
        val chapter = chapters(slug).firstOrNull { it.id == chapterId }
            ?: throw ApiException.Parse(IllegalStateException("capítulo $chapterId no está en $slug"))
        return "/series/$chapterType-$slug/capitulo/${chapter.name ?: chapter.id}"
    }

    private fun fetchHtml(path: String): String {
        val url = baseUrl.trimEnd('/') + "/" + path.trimStart('/')
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "text/html")
                .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ApiException.Http(response.code)
            response.body?.string().orEmpty()
        }
    }

    private fun absolute(url: String?): String? = coverUrlAbsoluta(url)

    private fun absolve(page: PagedDto<MangaSummaryDto>): PagedDto<MangaSummaryDto> = page.copy(items = page.items.map { it.copy(coverUrl = absolute(it.coverUrl)) })

    companion object {
        const val PERIOD_TOTAL = "total_ranking"
        const val PERIOD_MONTHLY = "monthly_ranking"
        private const val MAX_CHAPTER_PAGES = 100
        private val LEGACY_CHAPTER_URL = Regex("""(\d+)/(\d+)""")
        /** Id numérico heredado -> slug; slug o desconocido, tal cual. */
        fun slugFor(
            idOrSlug: String,
            list: List<MangaSummaryDto>,
        ): String {
            if (!idOrSlug.all { it.isDigit() }) return idOrSlug
            return list.firstOrNull { it.id == idOrSlug }?.slug ?: idOrSlug
        }

        /** URL de capítulo heredada Keiyoushi: `{mangaId}/{chapterId}`. */
        fun legacyChapterIds(path: String): Pair<String, String>? =
            LEGACY_CHAPTER_URL.matchEntire(path.trim('/'))?.destructured?.let { (a, b) -> a to b }

        private val WEB_CHAPTER_URL = Regex("""capitulo/(\d+)/comic-(.+)""")

        /**
         * ISO-8601 con microsegundos y Z (`2023-04-27T14:25:13.000000Z`).
         * SimpleDateFormat en vez de java.time: sin depender de API 26+.
         */
        fun parseIsoMillis(value: String?): Long? {
            if (value.isNullOrBlank()) return null
            val patterns =
                listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                    "yyyy-MM-dd'T'HH:mm:ssXXX",
                )
            for (pattern in patterns) {
                try {
                    val format = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                    format.timeZone = java.util.TimeZone.getTimeZone("UTC")
                    format.isLenient = false
                    return format.parse(value)?.time
                } catch (e: Exception) {
                    // probar el siguiente patrón
                }
            }
            return null
        }
    }
}

/**
 * Rankings con DTO real (HAR inicio→ranking): paginación Laravel en
 * la raíz, portadas relativas `/img/240/...` absolutizadas contra
 * olympusxyz.com a tamaño 360 vía [coverUrlAbsoluta].
 */
object OlympusRankingsParser {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    fun parse(body: String): RankingDto {
        val response =
            try {
                json.decodeFromString<OlympusRankingsResponseDto>(body)
            } catch (e: Exception) {
                throw ApiException.Parse(e)
            }
        return RankingDto(
            items =
            response.data.map { item ->
                MangaSummaryDto(
                    id = item.id.toString(),
                    slug = item.slug,
                    title = item.name,
                    coverUrl = coverUrlAbsoluta(item.cover),
                    type = item.type,
                )
            },
            page = response.currentPage,
            hasNext = response.currentPage < response.lastPage,
        )
    }
}

/**
 * Parser puente SOLO para respuestas sin cuerpo capturado
 * (new-chapters, catálogo /api/series): reconoce
 * array raíz o envoltorios data/results/items y paginación habitual,
 * y falla en voz alta si no reconoce la forma. Rankings, capítulos,
 * lista, detalle y lector ya usan DTOs reales y no pasan por aquí. Al
 * recapturar esos cuerpos, este puente se sustituye por DTOs.
 */
object OlympusResponseParser {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    private val arrayKeys = listOf("data", "results", "items", "series", "chapters", "rankings")

    fun pagedSummaries(
        body: String,
        page: Int,
    ): PagedDto<MangaSummaryDto> {
        val root = parse(body)
        val array =
            findArray(root)
                ?: throw ApiException.Parse(IllegalStateException("sin lista reconocible"))
        val items = array.mapNotNull { summaryOrNull(it) }
        if (array.isNotEmpty() && items.isEmpty()) {
            throw ApiException.Parse(IllegalStateException("items sin slug/título reconocibles"))
        }
        return PagedDto(items = items, page = page, hasNext = hasNext(root, items.isNotEmpty()))
    }

    fun chapters(body: String): List<ChapterDto> {
        val root = parse(body)
        val array =
            findArray(root)
                ?: throw ApiException.Parse(IllegalStateException("sin lista de capítulos reconocible"))
        val items = array.mapNotNull { chapterOrNull(it) }
        if (array.isNotEmpty() && items.isEmpty()) {
            throw ApiException.Parse(IllegalStateException("capítulos sin id reconocible"))
        }
        return items
    }

    private fun parse(body: String): JsonElement = try {
        json.parseToJsonElement(body)
    } catch (e: Exception) {
        throw ApiException.Parse(e)
    }

    private fun findArray(element: JsonElement): JsonArray? = when (element) {
        is JsonArray -> {
            element
        }
        is JsonObject -> {
            arrayKeys.firstNotNullOfOrNull { key ->
                when (val value = element[key]) {
                    is JsonArray -> value
                    is JsonObject -> findArray(value)
                    else -> null
                }
            }
        }
        else -> {
            null
        }
    }

    private fun hasNext(
        root: JsonElement,
        hasItems: Boolean,
    ): Boolean {
        val obj = root as? JsonObject ?: return hasItems
        val meta = (obj["meta"] as? JsonObject) ?: obj
        for (key in listOf("has_next", "hasNext", "has_more")) {
            (meta[key] as? JsonPrimitive)?.booleanOrNull?.let { return it }
        }
        for (key in listOf("next_page_url", "next")) {
            val value = meta[key] ?: (obj["links"] as? JsonObject)?.get("next")
            if (value != null) return (value as? JsonPrimitive)?.contentOrNull != null
        }
        val current = (meta["current_page"] as? JsonPrimitive)?.intOrNull
        val last = (meta["last_page"] as? JsonPrimitive)?.intOrNull
        if (current != null && last != null) return current < last
        return hasItems
    }

    private fun summaryOrNull(element: JsonElement): MangaSummaryDto? {
        val obj = element as? JsonObject ?: return null
        val serie =
            listOf("serie", "series", "manga", "comic")
                .firstNotNullOfOrNull { obj[it] as? JsonObject } ?: obj
        val slug = serie.text("slug") ?: serie.text("id") ?: obj.text("slug") ?: return null
        val title = serie.text("title") ?: serie.text("name") ?: obj.text("title") ?: return null
        return MangaSummaryDto(
            id = serie.text("id") ?: slug,
            slug = slug,
            title = title,
            coverUrl = serie.text("cover", "cover_url", "coverUrl", "image", "thumbnail", "portada"),
            rating = serie.number("rating", "score"),
            type = serie.text("type") ?: "comic",
        )
    }

    private fun chapterOrNull(element: JsonElement): ChapterDto? {
        val obj = element as? JsonObject ?: return null
        val id = obj.text("id") ?: obj.text("slug") ?: return null
        val name = obj.text("name")
        return ChapterDto(
            id = id,
            number =
            obj.number("number", "chapter_number", "chapter", "num")
                ?: name?.toDoubleOrNull(),
            title = obj.text("title"),
            publishedAt =
            obj.epochMillis("published_at", "created_at", "date", "publishedAt")
                ?: GeneratedOlympusApiAdapter.parseIsoMillis(
                    obj.text("published_at", "created_at", "date", "publishedAt"),
                ),
            language = obj.text("language", "lang"),
            name = name,
        )
    }

    private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.number(vararg keys: String): Double? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
    }

    private fun JsonObject.epochMillis(vararg keys: String): Long? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.longOrNull?.let { value ->
            if (value < 10_000_000_000L) value * 1000 else value
        }
    }
}

/**
 * Portadas: el sitio las da relativas (`/img/120/...webp`, HAR v2) y
 * el navegador las pide al espejo donde navega. Pero el espejo
 * `zonaolympus.unlimitedcalculators.com` responde 403 a peticiones
 * sin sesión (verificado 2026-12-27 en todos los tamaños), así que en
 * Mihon quedaban rotas; la misma ruta en `olympusxyz.com` responde
 * 200 image/webp sin headers especiales. Por eso las portadas se
 * absolutizan contra olympusxyz.com, no contra el baseUrl de la API,
 * y se pide el tamaño 360 del srcset (120/240 se ve borroso en la
 * cuadrícula; 360 pesa ~57 KB).
 */
internal fun coverUrlAbsoluta(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val limpia = url.trim()
    val path =
        when {
            limpia.startsWith("https://zonaolympus.unlimitedcalculators.com/") -> limpia.removePrefix("https://zonaolympus.unlimitedcalculators.com")
            limpia.startsWith("http://zonaolympus.unlimitedcalculators.com/") -> limpia.removePrefix("http://zonaolympus.unlimitedcalculators.com")
            limpia.startsWith("https://olympusxyz.com/") -> limpia.removePrefix("https://olympusxyz.com")
            limpia.startsWith("http://") || limpia.startsWith("https://") -> return limpia
            else -> "/" + limpia.trimStart('/')
        }
    return "https://olympusxyz.com" + path.replace(Regex("^/img/(120|240)/"), "/img/360/")
}
