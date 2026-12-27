@file:Suppress("ktlint:standard:filename")

package eu.kanade.tachiyomi.extension.es.olympus.api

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

    /**
     * Flujo no disponible: o no existe en el sitio (predictiva,
     * tendencia) o aún no tiene evidencia capturada. Falla en voz
     * alta en vez de inventar un endpoint.
     */
    class NotWired(
        val flow: String,
    ) : ApiException("Olympus: flujo no disponible ($flow)")
}
