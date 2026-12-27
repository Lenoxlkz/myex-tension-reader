package eu.kanade.tachiyomi.extension.es.olympus.api

/*
 * ENCHUFADO (aún sin código a propósito: el cliente generado no existe
 * hasta que llegue el OpenAPI saneado de Olympus).
 *
 * 1. Genera el cliente y los DTO tipados:
 *
 *      python3 scripts/openapi-to-kotlin.py \
 *          --openapi <olympus-openapi-saneado.json> \
 *          --package eu.kanade.tachiyomi.extension.es.olympus \
 *          --out-dir extensiones/es/olympus/src/main/kotlin/eu/kanade/tachiyomi/extension/es/olympus
 *
 *    Eso crea generated/GeneratedApi.kt y generated/GeneratedDtos.kt en el
 *    paquete eu.kanade.tachiyomi.extension.es.olympus.generated.
 *
 * 2. Sustituye este comentario por la implementación, con esta forma:
 *
 *      class GeneratedOlympusApiAdapter(
 *          private val generated: GeneratedApi,
 *          private val session: SessionProvider = NoSession,
 *      ) : OlympusApi {
 *          override suspend fun popular(page: Int): PopularDto =
 *              generated.<operacionPopulares>(page).toPopularDto()
 *          // ... un método por flujo de OlympusApi, convirtiendo los DTO
 *          // generados a los DTO de dto/Dtos.kt ...
 *      }
 *
 *    La conversión es el único sitio que conoce la forma real de Olympus:
 *    envoltorios (data/results/items), paginación (hasNext/next/total),
 *    id numérico frente a slug, portada relativa frente a absoluta y
 *    fechas (segundos, milisegundos o ISO) se normalizan ahí. La fuente,
 *    los mapeadores y la cadena de búsqueda no cambian.
 *
 * 3. En OlympusSource cambia PlaceholderOlympusApi(baseUrl, client) por
 *    GeneratedOlympusApiAdapter(GeneratedApi(baseUrl, client)).
 *
 * Sin credenciales en código: si Olympus requiere sesión, la aporta la
 * app anfitriona y se consulta vía SessionProvider (ver Session.kt). Las
 * cookies/tokens que trajera el HAR se ignoran, no se usan y se limpian.
 */
