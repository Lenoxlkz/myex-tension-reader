package eu.kanade.tachiyomi.extension.es.demo.api

/**
 * Sesión y Cloudflare como preocupación separada del cliente API.
 *
 * - Sin credenciales en código ni en el repo.
 * - Las cookies/tokens de un HAR se ignoran, no se usan y se limpian;
 *   nunca se commitean.
 * - Si el sitio requiere cuenta, la sesión la aporta la app anfitriona
 *   (WebView/cookies del sistema) y aquí solo se consulta su estado.
 */
interface SessionProvider {
    /** Cabeceras de sesión vigentes, o vacío si no hay sesión. */
    fun sessionHeaders(): Map<String, String> = emptyMap()

    /** true si la respuesta parece un desafío anti-bot/Cloudflare. */
    fun isChallenge(
        httpCode: Int,
        bodySnippet: String,
    ): Boolean = httpCode == 403 && ("cloudflare" in bodySnippet.lowercase() || "challenge" in bodySnippet.lowercase())
}

object NoSession : SessionProvider
