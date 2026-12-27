package eu.kanade.tachiyomi.extension.es.olympus.generated

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Generado por scripts/openapi-to-kotlin.py. Sin credenciales: la sesión, si hace falta, la aporta la app. */
class GeneratedApi(
    private val baseUrl: String,
    private val http: OkHttpClient = OkHttpClient(),
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    suspend fun postCapitulosChaptersRead(): String {
        val url = (baseUrl.trimEnd('/') + "/api/chapters/read").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getGenresStatuses(): String {
        val url = (baseUrl.trimEnd('/') + "/api/genres-statuses").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getRecientesLastChapters(): String {
        val url = (baseUrl.trimEnd('/') + "/api/last-chapters").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getRecientesNewChapters(page: Int): String {
        val url = (baseUrl.trimEnd('/') + "/api/new-chapters").toHttpUrl()
            .newBuilder()
            .addQueryParameter("page", page.toString())
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getRankingRankings(page: Int, period: String): String {
        val url = (baseUrl.trimEnd('/') + "/api/rankings").toHttpUrl()
            .newBuilder()
            .addQueryParameter("page", page.toString())
            .addQueryParameter("period", period.toString())
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getSeries(direction: String, page: Int, type: String, genres: Int? = null, status: Int? = null): String {
        val url = (baseUrl.trimEnd('/') + "/api/series").toHttpUrl()
            .newBuilder()
            .addQueryParameter("direction", direction.toString())
            .addQueryParameter("page", page.toString())
            .addQueryParameter("type", type.toString())
            .apply { genres?.let { addQueryParameter("genres", it.toString()) } }
            .apply { status?.let { addQueryParameter("status", it.toString()) } }
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getDetalleSeriesList(): String {
        val url = (baseUrl.trimEnd('/') + "/api/series/list").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getCapitulosSeriesChapters(serie: String, direction: String, page: Int, type: String): String {
        val url = (baseUrl.trimEnd('/') + "/api/series/${serie}/chapters").toHttpUrl()
            .newBuilder()
            .addQueryParameter("direction", direction.toString())
            .addQueryParameter("page", page.toString())
            .addQueryParameter("type", type.toString())
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getSeriesStatus(serie: String): String {
        val url = (baseUrl.trimEnd('/') + "/api/series/${serie}/status").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun postSsoCode(): String {
        val url = (baseUrl.trimEnd('/') + "/api/sso/code").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getUser(): String {
        val url = (baseUrl.trimEnd('/') + "/api/user").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun getCapitulosUser(user: String): String {
        val url = (baseUrl.trimEnd('/') + "/api/user/${user}").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

    suspend fun postViewsTrack(): JsonElement {
        val url = (baseUrl.trimEnd('/') + "/api/views/track").toHttpUrl()
            .newBuilder()
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val body = http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
            response.body?.string().orEmpty()
        }
        return json.decodeFromString(body)
    }

}
