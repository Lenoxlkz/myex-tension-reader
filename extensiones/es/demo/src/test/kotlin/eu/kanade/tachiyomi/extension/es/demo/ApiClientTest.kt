package eu.kanade.tachiyomi.extension.es.demo

import eu.kanade.tachiyomi.extension.es.demo.api.ApiClient
import eu.kanade.tachiyomi.extension.es.demo.api.ApiException
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** Cliente probado con respuestas simuladas, sin red real. */
class ApiClientTest {
    private fun clientReturning(
        code: Int,
        body: String,
        calls: AtomicInteger? = null,
    ): ApiClient {
        val http =
            OkHttpClient
                .Builder()
                .addInterceptor(
                    Interceptor { chain ->
                        calls?.incrementAndGet()
                        Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(code)
                            .message("test")
                            .body(body.toResponseBody("application/json".toMediaType()))
                            .build()
                    },
                ).build()
        return ApiClient("https://example.com", http, minIntervalMs = 0)
    }

    @Test
    fun `ranking parsea lista`() = runBlocking {
        val api = clientReturning(200, """{"items":[],"page":1,"hasNext":false}""")
        assertEquals(1, api.ranking(1).page)
    }

    @Test
    fun `401 es sesion requerida sin reintentos`() = runBlocking {
        val calls = AtomicInteger(0)
        val api = clientReturning(401, "{}", calls)
        val error = runCatching { api.popular(1) }.exceptionOrNull()
        assertTrue(error is ApiException.SessionRequired)
        assertEquals(1, calls.get())
    }

    @Test
    fun `503 reintenta con limite`() = runBlocking {
        val calls = AtomicInteger(0)
        val api = clientReturning(503, "{}", calls)
        val error = runCatching { api.trending(1) }.exceptionOrNull()
        assertTrue(error is ApiException.Http)
        assertEquals(ApiClient.MAX_ATTEMPTS, calls.get())
    }
}
