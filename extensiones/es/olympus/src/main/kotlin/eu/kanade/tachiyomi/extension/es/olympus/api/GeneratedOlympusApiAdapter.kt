package eu.kanade.tachiyomi.extension.es.olympus.api

import eu.kanade.tachiyomi.extension.es.olympus.dto.ChapterDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaDetailDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.MangaSummaryDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PageDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PagedDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PopularDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.PredictiveSearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.RankingDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.SearchDto
import eu.kanade.tachiyomi.extension.es.olympus.dto.TrendingDto
import eu.kanade.tachiyomi.extension.es.olympus.generated.GeneratedApi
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

/**
 * Adaptador del cliente generado desde el OpenAPI saneado de Olympus
 * (rae-web, HAR real saneado: 13 paths, hosts espejo
 * zonaolympus.unlimitedcalculators.com y olympusxyz.com; baseUrl = host
 * dominante, zonaolympus). Sin credenciales en código: la sesión, si
 * hace falta, la aporta la app anfitriona vía SessionProvider; las
 * cookies del HAR se ignoraron, no se usaron y se limpiaron.
 *
 * Cableado SOLO con lo que el HAR capturó de verdad:
 * - populares  -> GET /api/rankings?period=total_ranking
 * - ranking    -> GET /api/rankings?period=total_ranking|monthly_ranking
 *                 (únicos periodos observados; otro periodo falla en
 *                 voz alta, no se inventa)
 * - recientes  -> GET /api/new-chapters?page (también existe
 *                 /api/last-chapters sin paginar, no usado aquí)
 * - catálogo   -> GET /api/series?direction=asc&type=comic&page
 *                 (+ genres/status opcionales por id) vía [catalog];
 *                 la búsqueda sin texto cae en populares y con texto
 *                 solo filtra localmente (ver Searcher)
 * - capítulos  -> GET /api/series/{slug}/chapters?direction=desc&type&page
 *                 (type=comic por defecto; las novelas usan type=novel,
 *                 aún sin forma de saberlo sin detalle de serie)
 *
 * NO cableado porque el HAR no lo capturó (falla en voz alta con
 * [ApiException.NotWired], sin endpoints inventados): búsqueda,
 * predictiva, detalle de serie, páginas del lector, tendencia (sin
 * endpoint propio; el ranking mensual es lo más cercano) y login.
 *
 * LIMITACIÓN MAYOR: el HAR traía 0/193 cuerpos de respuesta, así que el
 * OpenAPI no declara esquemas de respuesta y el cliente generado
 * devuelve el cuerpo crudo como String. [OlympusResponseParser] parsea
 * de forma genérica y tolerante (array directo o envoltorios
 * data/results/items, campos slug/title/cover habituales) y falla en
 * voz alta si no reconoce la forma. Al recapturar con cuerpos, este
 * parser se sustituye por DTOs reales generados.
 */
class GeneratedOlympusApiAdapter(
    private val generated: GeneratedApi,
    @Suppress("unused") private val session: SessionProvider = NoSession,
    private val chapterType: String = "comic",
) : OlympusApi {

    override suspend fun popular(page: Int): PopularDto =
        OlympusResponseParser.pagedSummaries(
            generated.getRankingRankings(page, PERIOD_TOTAL), page,
        )

    override suspend fun latest(page: Int): LatestDto =
        OlympusResponseParser.pagedSummaries(generated.getRecientesNewChapters(page), page)

    override suspend fun ranking(page: Int, period: String): RankingDto {
        val periodApi = when (period.lowercase()) {
            "total", PERIOD_TOTAL -> PERIOD_TOTAL
            "monthly", "month", PERIOD_MONTHLY -> PERIOD_MONTHLY
            else -> throw ApiException.NotWired(
                "ranking period=$period (solo capturados: $PERIOD_TOTAL, $PERIOD_MONTHLY)",
            )
        }
        return OlympusResponseParser.pagedSummaries(
            generated.getRankingRankings(page, periodApi), page,
        )
    }

    /** Sin endpoint propio en el HAR: no se disfraza el ranking mensual. */
    override suspend fun trending(page: Int): TrendingDto =
        throw ApiException.NotWired("tendencia (sin endpoint propio capturado)")

    /**
     * Catálogo real capturado: GET /api/series con filtros por id.
     * genres/status son ids numéricos cuyos valores viven en
     * GET /api/genres-statuses (sin cuerpo capturado: aún no se pueden
     * ofrecer como filtros con nombre).
     */
    suspend fun catalog(
        page: Int,
        direction: String = "asc",
        type: String = "comic",
        genres: Int? = null,
        status: Int? = null,
    ): PagedDto<MangaSummaryDto> = OlympusResponseParser.pagedSummaries(
        generated.getSeries(direction, page, type, genres, status), page,
    )

    override suspend fun search(
        page: Int,
        query: String,
        filters: Map<String, String>,
    ): SearchDto = throw ApiException.NotWired(
        "búsqueda (ningún parámetro de búsqueda en el HAR; solo filtro local)",
    )

    override suspend fun predictiveSearch(query: String): PredictiveSearchDto =
        throw ApiException.NotWired("predictiva (sin endpoint capturado)")

    override suspend fun searchHtml(query: String): String =
        throw ApiException.NotWired("búsqueda HTML (selectores reales no capturados)")

    override suspend fun detail(id: String): MangaDetailDto =
        throw ApiException.NotWired(
            "detalle de serie (sin GET /api/series/{slug} en el HAR; ¿SSR?)",
        )

    /**
     * Capítulos por slug, paginando hasta página vacía o repetida
     * (el fin de paginación real se desconoce sin cuerpos: tope de
     * seguridad y deduplicado por id).
     */
    override suspend fun chapters(id: String): List<ChapterDto> {
        val all = mutableListOf<ChapterDto>()
        var previousIds: Set<String> = emptySet()
        for (page in 1..MAX_CHAPTER_PAGES) {
            val items = OlympusResponseParser.chapters(
                generated.getCapitulosSeriesChapters(id, "desc", page, chapterType),
            )
            if (items.isEmpty()) break
            val ids = items.map { it.id }.toSet()
            if (ids == previousIds) break
            previousIds = ids
            all += items.filter { chapter -> all.none { it.id == chapter.id } }
        }
        return all
    }

    override suspend fun pages(chapterId: String): List<PageDto> =
        throw ApiException.NotWired("páginas del lector (sin endpoint capturado)")

    companion object {
        const val PERIOD_TOTAL = "total_ranking"
        const val PERIOD_MONTHLY = "monthly_ranking"
        private const val MAX_CHAPTER_PAGES = 100
    }
}

/**
 * Parser genérico de respuestas mientras no haya cuerpos capturados.
 * Reconoce: array raíz, o objeto con array en data/results/items/
 * series/chapters (incluido data.data de paginadores tipo Laravel) y
 * paginación por next_page_url / has_next / current_page<last_page.
 * Sin señal de paginación, hasNext = hay items (Mihon pedirá la
 * siguiente y la vacía corta). Si no reconoce la forma, [ApiException.Parse]
 * en vez de devolver vacío silencioso.
 */
object OlympusResponseParser {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val arrayKeys = listOf("data", "results", "items", "series", "chapters", "rankings")

    fun pagedSummaries(body: String, page: Int): PagedDto<MangaSummaryDto> {
        val root = parse(body)
        val array = findArray(root)
            ?: throw ApiException.Parse(IllegalStateException("sin lista reconocible"))
        val items = array.mapNotNull { summaryOrNull(it) }
        if (array.isNotEmpty() && items.isEmpty()) {
            throw ApiException.Parse(IllegalStateException("items sin slug/título reconocibles"))
        }
        return PagedDto(items = items, page = page, hasNext = hasNext(root, items.isNotEmpty()))
    }

    fun chapters(body: String): List<ChapterDto> {
        val root = parse(body)
        val array = findArray(root)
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
        is JsonArray -> element
        is JsonObject -> arrayKeys.firstNotNullOfOrNull { key ->
            when (val value = element[key]) {
                is JsonArray -> value
                is JsonObject -> findArray(value)
                else -> null
            }
        }
        else -> null
    }

    private fun hasNext(root: JsonElement, hasItems: Boolean): Boolean {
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
        // Recientes puede traer el capítulo con la serie anidada.
        val serie = listOf("serie", "series", "manga", "comic")
            .firstNotNullOfOrNull { obj[it] as? JsonObject } ?: obj
        val slug = serie.text("slug") ?: serie.text("id") ?: obj.text("slug") ?: return null
        val title = serie.text("title") ?: serie.text("name") ?: obj.text("title") ?: return null
        return MangaSummaryDto(
            id = serie.text("id") ?: slug,
            slug = slug,
            title = title,
            coverUrl = serie.text("cover", "cover_url", "coverUrl", "image", "thumbnail", "portada"),
            rating = serie.number("rating", "score"),
        )
    }

    private fun chapterOrNull(element: JsonElement): ChapterDto? {
        val obj = element as? JsonObject ?: return null
        val id = obj.text("id") ?: obj.text("slug") ?: return null
        return ChapterDto(
            id = id,
            number = obj.number("number", "chapter_number", "chapter", "num"),
            title = obj.text("title", "name"),
            publishedAt = obj.epochMillis("published_at", "created_at", "date", "publishedAt"),
            language = obj.text("language", "lang"),
        )
    }

    private fun JsonObject.text(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key ->
            (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }

    private fun JsonObject.number(vararg keys: String): Double? =
        keys.firstNotNullOfOrNull { key ->
            (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
        }

    /** Solo epoch numérico (s o ms); fechas ISO quedan null hasta ver cuerpos reales. */
    private fun JsonObject.epochMillis(vararg keys: String): Long? =
        keys.firstNotNullOfOrNull { key ->
            (this[key] as? JsonPrimitive)?.longOrNull?.let { value ->
                if (value < 10_000_000_000L) value * 1000 else value
            }
        }
}
