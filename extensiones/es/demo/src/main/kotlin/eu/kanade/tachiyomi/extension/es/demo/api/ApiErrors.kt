@file:Suppress("ktlint:standard:filename")

package eu.kanade.tachiyomi.extension.es.demo.api

sealed class ApiException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class Network(
        cause: Throwable,
    ) : ApiException("Error de red", cause)

    class Http(
        val code: Int,
    ) : ApiException("HTTP $code")

    class Parse(
        cause: Throwable,
    ) : ApiException("Respuesta no reconocida", cause)

    /** La sesión expiró o hace falta cuenta: no reintentar en bucle. */
    class SessionRequired : ApiException("Se requiere sesión")

    /** Desafío anti-bot/Cloudflare: resolver fuera del cliente API. */
    class Challenge : ApiException("Desafío de verificación")
}
