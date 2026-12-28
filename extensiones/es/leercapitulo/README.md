# LeerCapitulo (es)

Extensión propia sobre el HTML de www.leercapitulo.co, sin cuenta
(el sitio no tiene registro de usuarios).

- Populares: sección «Tendencias» del inicio (viene en el HTML,
  sin petición aparte). Recientes: «Ultimos capitulos agregados».
- Búsqueda y filtros (género, temática, tipo, estado, orden) solo
  en el catálogo `/manga/?q=…`; el buscador del inicio no responde.
- Detalle con capítulos en la misma página; páginas del lector en
  `#lcPages img[data-src]`.
- El sitio limita a 1 petición cada 3 s: la extensión lo respeta
  con rate limit, así que navegar puede sentirse pausado.
- Compatible con la LeerCapitulo de Keiyoushi: mismo nombre,
  idioma, versionId, paquete y formato de URL de biblioteca
  (`/manga/<id>/<slug>/`, `/leer/<id>/<slug>/<número>/`), así las
  obras guardadas se reconectan. La firma es distinta: hay que
  desinstalar la anterior antes de instalar esta.
- Versión propia 1.6.1 (versionCode 1).
