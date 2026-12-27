package eu.kanade.tachiyomi.extension.es.demo.api

/**
 * Portadas absolutas contra el host público, patrón aprendido en la
 * primera extensión real (Olympus, 2026-12-27):
 *
 * - El sitio da las portadas relativas (`/img/120/...webp`) y el
 *   navegador las pide al espejo donde navega, con sesión.
 * - Ese espejo puede responder 403 a peticiones sin sesión; Mihon pide
 *   la imagen sin cookies y la portada queda rota, aunque en el
 *   navegador se vea bien.
 * - La misma ruta en el host público del sitio suele responder 200
 *   sin headers especiales. Por eso las portadas se absolutizan
 *   contra el host público, no contra el baseUrl de la API.
 * - Si el sitio sirve tamaños (`/img/120/`, `/img/240/`...), se pide
 *   uno mayor: el thumbnail chico se ve borroso en la cuadrícula.
 *
 * Antes de fijar estos valores, verificar anónimo (sin cookies) cada
 * host y tamaño candidato. Ver docs/PATRONES.md.
 *
 * @param publicBase host público sin barra final, p. ej.
 *   `https://example.com`.
 * @param mirrorHosts hosts espejo cuyas URL absolutas se reescriben a
 *   [publicBase] conservando la ruta.
 * @param sizeUpgrades pares (regex de ruta, reemplazo) para subir el
 *   tamaño del thumbnail, p. ej. `Regex("^/img/(120|240)/")` a
 *   `"/img/360/"`. Solo se aplica a rutas del propio sitio.
 */
class CoverUrls(
    private val publicBase: String,
    private val mirrorHosts: List<String> = emptyList(),
    private val sizeUpgrades: List<Pair<Regex, String>> = emptyList(),
) {
    /** URL absoluta de portada, o null si no hay portada. */
    fun absolutizar(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val limpia = url.trim()
        val base = publicBase.trimEnd('/')
        val path =
            when {
                limpia.startsWith("$base/") -> limpia.removePrefix(base)
                else -> {
                    val espejo = mirrorHosts.firstOrNull { host ->
                        limpia.startsWith("https://$host/") || limpia.startsWith("http://$host/")
                    }
                    when {
                        espejo != null -> limpia.substringAfter(espejo)
                        limpia.startsWith("http://") || limpia.startsWith("https://") -> return limpia
                        else -> "/" + limpia.trimStart('/')
                    }
                }
            }
        var ruta = path
        for ((regex, reemplazo) in sizeUpgrades) {
            ruta = ruta.replace(regex, reemplazo)
        }
        return base + ruta
    }
}
