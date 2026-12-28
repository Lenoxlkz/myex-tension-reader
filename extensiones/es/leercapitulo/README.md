# LeerCapitulo (es)

Extensión propia sobre el HTML de www.leercapitulo.co, sin cuenta
(el sitio no tiene registro de usuarios).

- Populares: sección «Tendencias» del inicio (viene en el HTML,
  sin petición aparte). Recientes: «Ultimos capitulos agregados».
- Búsqueda y filtros (género, temática, tipo, estado, orden) solo
  en el catálogo `/manga/?q=…`; el buscador del inicio no responde.
- Detalle con capítulos en la misma página; páginas del lector en
  `#lcPages img[data-src]`.
- Solo el lector está limitado: sus imágenes viven en el CDN
  `*.t34798ndc.com` y cargan progresivamente (unas 3-4 cada
  2-3 s); la extensión aplica ese ritmo solo a ese host.
  Portadas, detalle y lista de capítulos van sin límite.
- Compatible con la LeerCapitulo de Keiyoushi: mismo nombre,
  idioma, versionId, paquete y formato de URL de biblioteca
  (`/manga/<id>/<slug>/`, `/leer/<id>/<slug>/<número>/`), así las
  obras guardadas se reconectan. La firma es distinta: hay que
  desinstalar la anterior antes de instalar esta.
- Versión propia 1.6.2 (versionCode 2).
