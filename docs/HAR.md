# Guía HAR: captura y saneado

## Qué capturar

Por cada flujo, una captura limpia (recarga con la pestaña de red abierta):

| Flujo | Qué anotar |
|---|---|
| Populares | endpoint, parámetros de página, orden |
| Recientes | endpoint, parámetros de página |
| Ranking | endpoint, periodo (día/semana/mes) |
| Tendencia | endpoint, ventana de tiempo |
| Búsqueda | parámetro de texto, filtros, paginación |
| Buscador predictivo | petición al teclear en la cabecera, forma del JSON de sugerencias (ver BUSQUEDA.md) |
| Detalle | cómo se identifica la obra (id/slug) |
| Capítulos | orden, paginación si la hay, fechas |
| Páginas | cómo se construye la URL de imagen, headers necesarios |

## Saneado obligatorio

Un HAR crudo contiene la sesión completa. Antes de compartirlo o derivar
fixtures:

- Borra cabeceras `Cookie`, `Authorization`, `X-CSRF-*` y similares.
- Borra tokens en URLs y cuerpos (query `token=`, JSON `access_token`, etc.).
- Recorta respuestas al mínimo que la prueba necesita.
- Nunca commitees el HAR original; solo fixtures saneados.

Las cookies/tokens de un HAR **se ignoran, no se usan y se limpian**. Si una
prueba de red necesita sesión, se hace en el navegador de quien captura, no
reutilizando credenciales ajenas en código ni en fixtures.
