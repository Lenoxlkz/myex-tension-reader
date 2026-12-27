package eu.kanade.tachiyomi.extension.es.olympus.api

sealed class ApiException(message: String, cause: Throwable? = null) :
    Exception(message, cause) {
    class Network(cause: Throwable) : ApiException("Error de red", cause)
    class Http(val code: Int) : ApiException("HTTP $code")
    class Parse(cause: Throwable) : ApiException("Respuesta no reconocida", cause)

    /** La sesión expiró o hace falta cuenta: no reintentar en bucle. */
    class SessionRequired : ApiException("Se requiere sesión")

    /** Desafío anti-bot/Cloudflare: resolver fuera del cliente API. */
    class Challenge : ApiException("Desafío de verificación")

    /**
     * Esqueleto sin enchufar: el flujo aún no tiene cliente real porque
     * falta el OpenAPI saneado. Debe desaparecer al implementar el
     * adaptador generado; si aparece en uso real, es un error de montaje.
     */
    class NotWired(val flow: String) :
        ApiException("Olympus sin enchufar: falta el OpenAPI saneado (flujo: $flow)")
}
