package eu.kanade.tachiyomi.extension.es.leercapitulo

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.get
import keiyoushi.network.rateLimit
import keiyoushi.source.KeiSource
import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.source.model.SMangaUpdate
import keiyoushi.utils.asJsoup
import keiyoushi.utils.firstInstanceOrNull
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import kotlin.time.Duration.Companion.seconds

/**
 * LeerCapitulo (es): HTML propio con clases `lc-*`, sin cuenta ni
 * API JSON. Mapeo HAR con cuerpos del 2026-12-27.
 *
 * Compatibilidad con la extensión de Keiyoushi (la biblioteca se
 * reconecta): nombre LeerCapitulo, lang es, versionId 1, paquete
 * eu.kanade.tachiyomi.extension.es.leercapitulo,
 * `manga.url` = `/manga/<id-corto>/<slug>/` y
 * `chapter.url` = `/leer/<id-corto>/<slug>/<número>/`.
 *
 * Flujos: populares = sección «Tendencias» del inicio (viene en el
 * HTML, sin petición aparte); recientes = «Ultimos capitulos
 * agregados» del inicio; búsqueda y filtros solo en el catálogo
 * `/manga/?q=…` (el buscador del inicio no responde); detalle con
 * capítulos en la misma página; páginas en `#lcPages img[data-src]`.
 * Solo el lector está limitado: sus imágenes viven en el CDN
 * `*.t34798ndc.com` y cargan progresivamente (unas 3-4 cada
 * 2-3 s), así que el rate limit va solo para ese host. Portadas
 * (`/covers/…` en el host del sitio), detalle y capítulos van
 * sin límite artificial.
 */
@Source
abstract class LeerCapituloSource : KeiSource() {
    override fun OkHttpClient.Builder.configureClient() =
        rateLimit(3, 2.seconds) { it.host.endsWith(".t34798ndc.com") }

    override suspend fun getPopularMangaList(page: Int): MangasPage {
        val document = client.get(baseUrl, Fetch.DOCUMENT).asJsoup()
        return MangasPage(LeerCapituloParser.parsePopular(document), false)
    }

    override suspend fun getLatestMangaList(page: Int): MangasPage {
        val document = client.get(baseUrl, Fetch.DOCUMENT).asJsoup()
        return MangasPage(LeerCapituloParser.parseLatest(document), false)
    }

    override suspend fun getSearchMangaList(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
        val url =
            "$baseUrl/manga/"
                .toHttpUrl()
                .newBuilder()
                .apply {
                    if (query.isNotBlank()) addQueryParameter("q", query)
                    addUriPart("genre", filters.firstInstanceOrNull<GenreFilter>())
                    addUriPart("theme", filters.firstInstanceOrNull<ThemeFilter>())
                    addUriPart("type", filters.firstInstanceOrNull<TypeFilter>())
                    addUriPart("status", filters.firstInstanceOrNull<StatusFilter>())
                    addUriPart("sort", filters.firstInstanceOrNull<SortFilter>())
                    if (page > 1) addQueryParameter("page", page.toString())
                }.build()
        val document = client.get(url, Fetch.DOCUMENT).asJsoup()
        val (mangas, hasNext) = LeerCapituloParser.parseCatalog(document)
        return MangasPage(mangas, hasNext)
    }

    private fun HttpUrl.Builder.addUriPart(
        name: String,
        filter: UriPartFilter?,
    ) {
        filter?.toUriPart()?.takeIf { it.isNotEmpty() }?.let {
            addQueryParameter(name, it)
        }
    }

    override fun getFilterList(data: JsonElement?): FilterList = FilterList(
        Filter.Header("La búsqueda y los filtros funcionan en el catálogo."),
        GenreFilter(),
        ThemeFilter(),
        TypeFilter(),
        StatusFilter(),
        SortFilter(),
    )

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (url.host != baseUrl.toHttpUrl().host) return null
        if (url.pathSegments.firstOrNull() != "manga" || url.pathSize < 3) return null
        val response = client.get(baseUrl + url.encodedPath, Fetch.DOCUMENT)
        val path = response.request.url.encodedPath
        return LeerCapituloParser.parseDetails(response.asJsoup()).apply {
            this.url = path
        }
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val document = client.get(baseUrl + manga.url, Fetch.DOCUMENT).asJsoup()
        return SMangaUpdate(
            LeerCapituloParser.parseDetails(document),
            LeerCapituloParser.parseChapters(document),
        )
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val document = client.get(baseUrl + chapter.url, Fetch.DOCUMENT).asJsoup()
        return LeerCapituloParser.parsePages(document)
    }
}
