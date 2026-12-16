# YoutuberViewer — Registro de progreso

Documento de traspaso entre sesiones. Cada fase añade su resumen al final.

## Objetivo
App Android (Java + XML Views, sin lambdas — ver `AGENTS.md`) que envuelve m.youtube.com y añade:
AdBlock integrado, reproductor nativo con el formato 1080p de mayor bitrate (vía yt-dlp),
SponsorBlock y descargas. AdBlock y yt-dlp se actualizan en tiempo de ejecución sin publicar APK.

Plan completo: arquitectura híbrida (WebView para navegar + reproductor Media3 alimentado por yt-dlp),
desactivable en Ajustes.

## Entorno de compilación (esta máquina)
- AGP 8.7.3, Gradle 8.9, compileSdk/targetSdk 35, JDK 17 (el JDK 25 del sistema NO sirve para Gradle 8.9).
- Se reutilizan herramientas ya instaladas en la máquina (solo lectura):
  - SDK: `/home/eryos/Documentos/ChatGPT/Apk app camiones/.local/android-sdk` (referenciado en `local.properties`, no versionado)
  - JDK 17: `/home/eryos/Documentos/ChatGPT/Apk app camiones/.local/jdk`
  - Gradle 8.9: `.../conga-android/.gradle-user/wrapper/dists/gradle-8.9-bin/.../gradle-8.9/bin/gradle`
- `GRADLE_USER_HOME=.gradle-user` dentro del proyecto (ignorado por git).
- En el sandbox de Claude Code hay que pasar el proxy a la JVM (`-Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=3128`
  + usuario/contraseña de `CLOUDSDK_PROXY_*` y `-Djdk.http.auth.tunneling.disabledSchemes=`) vía `GRADLE_OPTS`.
- Comandos: `gradle :app:testDebugUnitTest`, `gradle :app:assembleDebug`.
- Falta el `gradle-wrapper.jar`: generar con `gradle wrapper` cuando se quiera `./gradlew`.

## Fases
1. Esqueleto — HECHO
2. AdBlock — HECHO
3. yt-dlp + runtime JS — HECHO
4. Reproductor nativo — pendiente
5. SponsorBlock — pendiente
6. Descargas — pendiente
7. Actualizaciones + Ajustes — pendiente

### Fase 1 — Esqueleto
- Proyecto Gradle (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`), dependencias ya declaradas
  para todas las fases.
- `MainBrowserActivity`: WebView de m.youtube.com con JS, DOM storage, cookies de terceros, user agent sin la
  marca `; wv` (para que Google permita el login), botón flotante con menú, gestión de "atrás".
- `YoutubeChromeClient`: pantalla completa de vídeo en el WebView.
- `YoutubeWebViewClient`: mantiene YouTube/Google login dentro de la app, el resto al navegador externo.
- `YoutubeUrls`: reconocimiento de URLs y extracción de videoId (/watch, /shorts, youtu.be).

### Fase 2 — AdBlock
- `adblock-rules/` es la fuente única de reglas: se empaqueta en el APK (tarea `bundleAdBlockRules` →
  `assets/adblock`) y se publica en un repo GitHub para actualizaciones remotas. Ver `adblock-rules/README.md`.
  Tras editar reglas: `python3 adblock-rules/update_manifest.py` (hashes + versión).
- `FilterListParser` (subconjunto ABP) → `AdBlockEngine` (dominios en HashSet + patrones de URL, excepciones `@@`).
  EasyList se carga en modo `domainRulesOnly` por rendimiento.
- `AdBlockRulesRepository`: instala reglas del APK, carga en memoria, `updateFromRemote(manifestUrl, versionCode)`
  descarga a directorio staging, verifica SHA-256 y activa por renombrado. Avisa a la UI con `RuleSetChangeListener`.
- `CosmeticScriptInjector`: CSS cosmético + scriptlets (`youtube-scriptlets.js`: elimina `adPlacements/playerAds/adSlots`
  de JSON.parse, fetch().json() y `ytInitialPlayerResponse`; respaldo que salta anuncios visibles) con
  `addDocumentStartJavaScript` y reinyección en onPageStarted/Finished.
- `YoutubeWebViewClient.shouldInterceptRequest` devuelve respuesta vacía para peticiones bloqueadas.
- Tests: `AdBlockEngineTest` (7 tests, pasan).

### Fase 3 — yt-dlp
- youtubedl-android 0.18.1 trae yt-dlp 2025.11.12 (con `yt_dlp_ejs`), Python, ffmpeg y **QuickJS** (`libqjs.so`);
  la librería ya añade `--js-runtimes quickjs:...` y `--ffmpeg-location` sola. No hace falta empaquetar runtime JS.
- `YtDlpRuntime.ensureInitialized` (hilo de fondo), `YtDlpStreamExtractor.extract(videoId)` → `--dump-json` parseado
  con Gson a `StreamInfo/StreamFormat`, caché `ExtractionCache` (4 h, 30 entradas).
- `YoutubeCookieExporter`: cookies del WebView → fichero Netscape para `--cookies` (ajuste `share_session_with_ytdlp`).
  Con cuenta Premium, yt-dlp puede ver el formato Premium (616, m3u8) — aún no se reproduce (solo https directo).
- `BestBitrateFormatSelector`: ≤ altura máx., más fps, códec preferido, AV1>VP9>AVC con decodificador HW
  (`HardwareCodecSupport`), mayor bitrate; excluye HDR; audio pista original sin DRC y mayor abr.
- `settings/AppPreferences`: claves y valores por defecto de todos los ajustes.
- Tests: `BestBitrateFormatSelectorTest` (6, pasan).
