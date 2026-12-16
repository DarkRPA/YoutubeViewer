# Reglas remotas de YoutuberViewer

Esta carpeta es la **fuente única** de las reglas que la app actualiza sin publicar una nueva versión:

- Se empaqueta dentro del APK (tarea Gradle `bundleAdBlockRules` → `assets/adblock`) como reglas iniciales/offline.
- Se publica tal cual en un repositorio GitHub público. La app descarga `manifest.json` desde la URL configurada
  en Ajustes (por defecto `AppPreferences.DEFAULT_ADBLOCK_MANIFEST_URL`) cada 24 h o con "Actualizar ahora".

## `innertube-rules.json`
La app es un cliente nativo: obtiene los feeds de la API interna de YouTube (Innertube) y los vídeos con yt-dlp,
así que nunca reproduce anuncios. Este fichero indica cómo interpretar las respuestas de Innertube:

| Campo | Uso |
|---|---|
| `videoRendererKeys`, `lockupKeys`, `lockupVideoContentTypes` | Estructuras que son vídeos normales. |
| `shortsKeys` | Estructuras que son Shorts. |
| `adKeys` | **AdBlock**: estructuras de anuncios/promociones que se descartan completas. |
| `skippedSubtreeKeys` | Partes de la respuesta que no contienen elementos del feed. |

Si YouTube renombra una estructura (p. ej. `videoRenderer` → `lockupViewModel`) o añade un nuevo formato de
anuncio, basta con editar este fichero y publicarlo. Los campos que falten usan los valores por defecto de
`InnertubeRules.java`.

## Publicar una actualización
1. Editar `innertube-rules.json`.
2. Ejecutar `python3 update_manifest.py` (recalcula SHA-256 y sube `version`).
3. Hacer push al repositorio de reglas.

## Formato de `manifest.json`
| Campo | Descripción |
|---|---|
| `version` | Entero creciente. Solo se descarga si es mayor que la versión instalada. |
| `minAppVersionCode` | La app ignora el manifest si su `versionCode` es menor. |
| `files[].url` | Absoluta o relativa a la URL del manifest. |
| `files[].sha256` | Hash del fichero (obligatorio para ficheros propios). |
| `files[].type` | `innertube`. Los tipos desconocidos se ignoran. |
