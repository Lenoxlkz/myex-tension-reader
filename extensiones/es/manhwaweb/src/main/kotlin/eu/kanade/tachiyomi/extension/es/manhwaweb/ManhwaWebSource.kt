package eu.kanade.tachiyomi.extension.es.manhwaweb

import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.DetailDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.LatestDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.LibraryDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.NuevosDto
import eu.kanade.tachiyomi.extension.es.manhwaweb.dto.PagesDto
import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.get
import keiyoushi.source.KeiSource
import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.source.model.SMangaUpdate
import keiyoushi.utils.parseAs
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * ManhwaWeb (es) sobre su API JSON pública, sin cuenta.
 *
 * Compatibilidad con la extensión de Keiyoushi (biblioteca se
 * reconecta): nombre ManhwaWeb, lang es, versionId 1, paquete
 * eu.kanade.tachiyomi.extension.es.manhwaweb, `manga.url` =
 * `manhwa/<slug>_<timestamp>` y `chapter.url` =
 * `/leer/<real_id>-<capítulo>[_<versión>]`.
 *
 * Flujos (HAR 2026-12-27 + verificación API pública): populares =
 * top de `/manhwa/nuevos`; recientes = `/latest/new-manhwa`;
 * búsqueda y filtros = `/manhwa/library` paginado (page desde 0);
 * detalle y capítulos = `/manhwa/see/<real_id>`; páginas =
 * `/chapters/see_new/<id-capítulo>`. No hay predictiva: la búsqueda
 * del sitio es directa contra la biblioteca.
 */
@Source
abstract class ManhwaWebSource : KeiSource() {

    private val apiUrl = "https://api.manhwaweb.com"

    override suspend fun getPopularMangaList(page: Int): MangasPage {
        val result = client.get("$apiUrl/manhwa/nuevos", Fetch.XHR).parseAs<NuevosDto>()
        val mangas = (result.top.esp + result.top.raw)
            .distinctBy { it.realId }
            .sortedByDescending { it.views }
            .map { it.toSManga() }
        return MangasPage(mangas, false)
    }

    override suspend fun getLatestMangaList(page: Int): MangasPage {
        val result = client.get("$apiUrl/latest/new-manhwa", Fetch.XHR).parseAs<LatestDto>()
        val mangas = (result.data.esp + result.data.raw + result.data.all)
            .filter { it.realId.isNotBlank() }
            .distinctBy { it.realId }
            .sortedByDescending { it.latestChapterDate }
            .map { it.toSManga() }
        return MangasPage(mangas, false)
    }

    override suspend fun getSearchMangaList(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
        val url = "$apiUrl/manhwa/library".toHttpUrl().newBuilder()
            .addQueryParameter("buscar", query)
        var orderItem = "popularidad"
        var orderDir = "asc"
        filters.forEach { filter ->
            when (filter) {
                is UriPartFilter -> {
                    val param = when (filter.name) {
                        "Tipo" -> "tipo"
                        "Demografía" -> "demografia"
                        "Estado" -> "estado"
                        "Erótico" -> "erotico"
                        else -> null
                    }
                    if (param != null) url.addQueryParameter(param, filter.toUriPart())
                }

                is GenreFilter -> {
                    val selected = filter.state.filter { it.state }
                        .joinToString("a") { it.id.toString() }
                    if (selected.isNotEmpty()) url.addQueryParameter("generes", selected)
                }

                is SortByFilter -> {
                    orderItem = filter.selected
                    orderDir = if (filter.state!!.ascending) "asc" else "desc"
                }

                else -> {}
            }
        }
        url.addQueryParameter("order_item", orderItem)
        url.addQueryParameter("order_dir", orderDir)
        url.addQueryParameter("page", (page - 1).toString())
        val result = client.get(url.build(), Fetch.XHR).parseAs<LibraryDto>()
        return MangasPage(result.data.map { it.toSManga() }, result.hasNextPage)
    }

    override fun getFilterList(data: JsonElement?): FilterList = FilterList(
        typeFilter(),
        demographyFilter(),
        statusFilter(),
        eroticFilter(),
        GenreFilter("Géneros", genres()),
        sortFilter(),
    )

    override fun getMangaUrl(manga: SManga): String = "$baseUrl/${manga.url.trimStart('/')}"

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (url.host != baseUrl.toHttpUrl().host) return null
        val realId = url.pathSegments.lastOrNull { it.isNotEmpty() } ?: return null
        return detail(realId).toSManga()
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val dto = detail(realIdFromUrl(manga.url))
        return SMangaUpdate(
            if (fetchDetails) dto.toSManga() else manga,
            if (fetchChapters) dto.toChapters() else chapters,
        )
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val chapterId = chapter.url.trimEnd('/').substringAfterLast('/')
        val result = client.get("$apiUrl/chapters/see_new/$chapterId", Fetch.XHR)
            .parseAs<PagesDto>()
        return result.images.filter { it.startsWith("http") }
            .mapIndexed { index, image -> Page(index, imageUrl = image) }
    }

    private suspend fun detail(realId: String): DetailDto =
        client.get("$apiUrl/manhwa/see/$realId", Fetch.XHR).parseAs<DetailDto>()

    companion object {
        /** real_id desde `manhwa/<real_id>`, `/manga/<real_id>` o pelado. */
        fun realIdFromUrl(url: String): String = url
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')
            .substringAfterLast('/')
    }
}
