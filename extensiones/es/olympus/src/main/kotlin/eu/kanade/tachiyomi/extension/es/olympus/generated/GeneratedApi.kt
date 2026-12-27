package eu.kanade.tachiyomi.extension.es.olympus.generated

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Generado por scripts/openapi-to-kotlin.py. Sin credenciales: la
 * sesión, si hace falta, la aporta la app. No editar a mano.
 */
class GeneratedApi(
    private val baseUrl: String,
    private val http: OkHttpClient = OkHttpClient(),
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    suspend fun postCapitulosChaptersRead(body: PostCapitulosChaptersReadRequest): PostCapitulosChaptersReadResponse200 {
        val url =
            (baseUrl.trimEnd('/') + "/api/chapters/read")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return json.decodeFromString(responseBody)
    }

    suspend fun getGenresStatuses(): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/genres-statuses")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getRecientesLastChapters(): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/last-chapters")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getRecientesNewChapters(page: Int): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/new-chapters")
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("page", page.toString())
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getRankingRankings(
        page: Int,
        period: String,
    ): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/rankings")
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("page", page.toString())
                .addQueryParameter("period", period.toString())
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getSeries(
        direction: String,
        page: Int,
        type: String,
        genres: Int? = null,
        status: Int? = null,
    ): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/series")
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("direction", direction.toString())
                .addQueryParameter("page", page.toString())
                .addQueryParameter("type", type.toString())
                .apply { genres?.let { addQueryParameter("genres", it.toString()) } }
                .apply { status?.let { addQueryParameter("status", it.toString()) } }
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getDetalleSeriesList(): GetDetalleSeriesListResponse200 {
        val url =
            (baseUrl.trimEnd('/') + "/api/series/list")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return json.decodeFromString(responseBody)
    }

    suspend fun getCapitulosSeriesChapters(
        serie: String,
        direction: String,
        page: Int,
        type: String,
    ): GetCapitulosSeriesChaptersResponse200 {
        val url =
            (baseUrl.trimEnd('/') + "/api/series/$serie/chapters")
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("direction", direction.toString())
                .addQueryParameter("page", page.toString())
                .addQueryParameter("type", type.toString())
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return json.decodeFromString(responseBody)
    }

    suspend fun getSeriesStatus(serie: String): GetSeriesStatusResponse200 {
        val url =
            (baseUrl.trimEnd('/') + "/api/series/$serie/status")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return json.decodeFromString(responseBody)
    }

    suspend fun postSsoCode(): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/sso/code")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(ByteArray(0).toRequestBody())
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getPaginasSsoConsume(
        code: String,
        to: String,
    ): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/sso/consume")
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("code", code.toString())
                .addQueryParameter("to", to.toString())
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun getUser(): GetUserResponse200 {
        val url =
            (baseUrl.trimEnd('/') + "/api/user")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return json.decodeFromString(responseBody)
    }

    suspend fun getCapitulosUser(user: String): String {
        val url =
            (baseUrl.trimEnd('/') + "/api/user/$user")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        return responseBody
    }

    suspend fun postViewsTrack(body: PostViewsTrackRequest) {
        val url =
            (baseUrl.trimEnd('/') + "/api/views/track")
                .toHttpUrl()
                .newBuilder()
                .build()
        val request =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        val responseBody =
            http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code} en " + url.encodedPath }
                response.body?.string().orEmpty()
            }
        // 204/sin cuerpo: nada que decodificar.
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
