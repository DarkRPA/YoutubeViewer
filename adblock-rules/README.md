# Reglas del AdBlock de YoutuberViewer

Esta carpeta es la **fuente única** de las reglas del AdBlock:

- Se empaqueta dentro del APK (tarea Gradle `bundleAdBlockRules`) como reglas iniciales/offline.
- Se publica tal cual en un repositorio GitHub público. La app descarga `manifest.json` desde la URL
  configurada en Ajustes (por defecto `AdBlockSettings.DEFAULT_MANIFEST_URL`) y actualiza las reglas sin
  necesidad de publicar una nueva versión de la app.

## Publicar una actualización
1. Editar `youtube-network.txt`, `youtube-cosmetic.css` o `youtube-scriptlets.js`.
2. Ejecutar `python3 update_manifest.py` (recalcula SHA-256 y sube `version`).
3. Hacer push al repositorio de reglas. Los dispositivos lo aplicarán en su próxima comprobación (cada 24 h
   o con "Actualizar ahora" en Ajustes).

## Formato de `manifest.json`
| Campo | Descripción |
|---|---|
| `version` | Entero creciente. Solo se descarga si es mayor que la versión instalada. |
| `minAppVersionCode` | La app ignora el manifest si su `versionCode` es menor. |
| `files[].url` | Absoluta o relativa a la URL del manifest. |
| `files[].sha256` | Obligatorio para ficheros propios; `null` para listas de terceros (se refrescan cada 3 días). |
| `files[].type` | `network` (filtros ABP), `cosmetic` (CSS) o `scriptlet` (JS al inicio del documento). |
| `files[].domainRulesOnly` | Para listas grandes: solo carga bloqueos `||dominio^`. |
