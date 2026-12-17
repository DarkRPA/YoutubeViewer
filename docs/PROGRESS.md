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
- Variables extra necesarias en el sandbox: `-Djava.io.tmpdir=$TMPDIR` en GRADLE_OPTS y
  `ANDROID_USER_HOME=.android-user` (keystore debug; ignorado por git).
- APKs por ABI (splits): `app-arm64-v8a-debug.apk` ≈ 65 MB, `app-x86_64-debug.apk` ≈ 68 MB.
- Falta el `gradle-wrapper.jar`: generar con `gradle wrapper` cuando se quiera `./gradlew`.

## Fases
1. Esqueleto — HECHO
2. AdBlock — HECHO
3. yt-dlp + runtime JS — HECHO
4. Reproductor nativo — HECHO
5. SponsorBlock — HECHO
6. Descargas — HECHO
7. Actualizaciones + Ajustes — HECHO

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

### Fase 4 — Reproductor nativo
- `VideoNavigationInterceptor`: si `native_player_enabled`, abre `NativePlayerActivity` para /watch y youtu.be
  (los Shorts se quedan en el WebView). Detección en `shouldOverrideUrlLoading` (cargas completas) y en
  `doUpdateVisitedHistory` (navegación SPA con pushState); después pausa vídeos y hace `goBack()`.
- `NativePlayerActivity`: extracción en hilo de fondo → `BestBitrateFormatSelector` → `StreamMediaSourceFactory`
  (Progressive vídeo + audio con `MergingMediaSource`, cabeceras de yt-dlp). Reintenta una vez con extracción
  nueva ante error HTTP (URL caducada). Panel de error con "Reintentar" y "Ver en la web"
  (`MainBrowserActivity.createWebViewPlaybackIntent` → bypass del interceptor para ese vídeo).
  Botón (i) muestra superposición con formato/códec/bitrate elegidos.
- Sin pre-extracción al tocar miniaturas (se descartó: lanzaría procesos Python al hacer scroll). La caché
  sí evita re-extraer un vídeo ya visto.
- Riesgo pendiente de verificar en dispositivo: peticiones de rango abiertas a googlevideo (yt-dlp usa chunks
  de 10 MB); si hay cortes, implementar un DataSource por chunks.

### Fase 5 — SponsorBlock
- `SponsorBlockClient`: API por prefijo de hash SHA-256 (4 caracteres, privacidad), solo `actionType=skip`,
  404 = sin segmentos. `SegmentSkipController` comprueba la posición cada 400 ms y salta cada segmento una vez
  (Toast). Los inicios se marcan en la barra con `setExtraAdGroupMarkers`.
- Se consulta en paralelo a la extracción; si falla, se ignora. Ajustes: `sponsorblock_enabled`,
  `sponsorblock_categories` (por defecto sponsor, selfpromo, interaction).
- Tests: `SponsorBlockClientTest` (3, pasan). Total 16 tests.

### Fase 6 — Descargas
- `VideoDownloadScheduler.enqueue(ctx, videoId, title)` → `VideoDownloadWorker` (WorkManager, foreground dataSync,
  trabajo único por vídeo). yt-dlp: `-f bv*+ba/b -S res:<max>,fps,vcodec:<mejor HW>,br --merge-output-format mp4/mkv`,
  cookies opcionales. Progreso por `Function3` → notificación con botón Cancelar (`destroyProcessById`).
- `DownloadPublisher`: Android 10+ → MediaStore `Download/YoutuberViewer`; Android 8-9 → carpeta externa de la app.
- Entradas: botón de descarga del reproductor nativo y opción "Descargar vídeo" del menú del navegador.
- Permiso POST_NOTIFICATIONS solicitado al abrir la app (Android 13+).

### Fase 7 — Actualizaciones independientes + Ajustes
- `UpdateScheduler.schedulePeriodicUpdates` (desde `YoutuberViewerApplication`): dos trabajos periódicos de 24 h
  con red. `runUpdatesNow` para el botón "Actualizar ahora" (tag `manual-update`).
- `YtDlpUpdateWorker`: `YoutubeDL.updateYoutubeDL(ctx, _STABLE|_NIGHTLY)` según ajuste `ytdlp_update_channel`.
- `AdBlockRulesUpdateWorker`: `AdBlockRulesRepository.updateFromRemote(manifestUrl, versionCode)`.
- `UpdateStatusStore`: resultado y fecha de la última comprobación (mostrados en Ajustes).
- `SettingsActivity` + `res/xml/preferences.xml`: reproductor nativo on/off, resolución máx., códec preferido,
  compartir sesión con yt-dlp, SponsorBlock + categorías, URL del manifest, canal de yt-dlp, estado y versión.
- Lint: 0 errores (se corrigió `NewApi` en MediaStore y `toLowerCase` sin `Locale.ROOT`).

## Estado de verificación
- Compila (`assembleDebug`), 16 tests unitarios pasan, lint sin errores.
- NO probado en ejecución: el sandbox no tiene /dev/kvm ni dispositivo. Pendiente probar en móvil real:
  login de Google en el WebView, bloqueo de anuncios (feed y pre-roll en modo WebView), apertura del reproductor
  nativo desde el feed (pushState), reproducción 1080p sin cortes (riesgo de rangos abiertos a googlevideo),
  SponsorBlock, descarga a Descargas/YoutuberViewer, "Actualizar ahora".

## Pendiente / siguientes pasos
1. **Crear el repo público de reglas** y poner su URL en `AppPreferences.DEFAULT_ADBLOCK_MANIFEST_URL`
   (ahora apunta a `CAMBIAR_USUARIO`; hasta entonces la actualización del AdBlock falla con 404 y se usan las
   reglas del APK).
2. Firma de release (`signingConfigs`) y `gradle wrapper` para tener `./gradlew`.
3. Posibles mejoras: soportar el formato Premium HLS (616) añadiendo `media3-exoplayer-hls`, reproducción en
   segundo plano (MediaSessionService), DataSource por chunks si googlevideo limita los rangos abiertos.

---
# v2 — Cliente nativo (Innertube + yt-dlp), diseño morado
Petición tras probar la v1: cliente 100 % nativo, acento morado, layouts tipo YouTube, comentarios estilo Twitch
(el vídeo se encoge), likes/dislikes (Return YouTube Dislike), minijuego durante cargas/descargas, feed de
recomendados y Shorts sin WebView (API Innertube con la cuenta del usuario), pull-to-refresh, doble tap ±10 s,
secciones Búsqueda/Suscripciones/Descargas y ajuste para ocultar Shorts. Plan en 7 fases (v2-1 … v2-7).

### v2-1 — Base de diseño y navegación (HECHO)
- Tema Material 3 claro/oscuro con primario `#8B5CF6` (`values/colors.xml`, `values-night/`), iconos vectoriales
  propios (`drawable/ic_*.xml`), animaciones de ventana y de lista (`anim/`).
- `ui/MainActivity` (launcher y enlaces de YouTube): toolbar (buscar, cuenta, ajustes) + BottomNavigation
  (Inicio, Shorts, Suscripciones, Descargas) con fragmentos conservados (show/hide). `ReloadableContent` para
  recargar tras login y "volver arriba" al repulsar una pestaña. `VideoNavigator.openVideo` punto único.
- `session/LoginActivity` (único WebView de la app) + `YoutubeSession` (cookies, SAPISID, logout).
- Eliminada la navegación WebView (`MainBrowserActivity`, clientes WebView, interceptor). Ajuste
  `native_player_enabled` sustituido por `hide_shorts`. "Ver en la web" del reproductor → abre la app/navegador.
- Pestañas provisionales (`FeedFragment`, `ShortsFragment`, `DownloadsFragment`, `SearchActivity`).
- Dependencias nuevas: Glide 4.16, RecyclerView, SwipeRefreshLayout, ViewPager2, ConstraintLayout, Fragment.

### v2-2 — Innertube (HECHO)
- `innertube/InnertubeClient`: POST a `youtubei/v1/{browse,search,next,reel/reel_watch_sequence}` con cliente WEB.
  Versión del cliente leída de `ytcfg` de la portada (cache 24 h en SharedPreferences, fallback
  `2.20261216.00.00`). Con sesión: `Cookie` + `Authorization: SAPISIDHASH … [SAPISID1PHASH …] [SAPISID3PHASH …]`.
- `RendererWalker`: recorrido genérico (no depende de rutas) → `FeedPage` (items sin duplicados + último
  `continuationItemRenderer`). Descarta `adKeys`, no entra en `skippedSubtreeKeys`.
- `VideoItemParser`: `videoRenderer`/`compactVideoRenderer`, `lockupViewModel` (inicio/relacionados 2026) y
  `shortsLockupViewModel`/`reelItemRenderer` (Shorts, con `sequenceParams`).
- `WatchPageParser` (next), `CommentsParser` (une `commentThreadRenderer.commentKey` con
  `frameworkUpdates…commentEntityPayload`), `ShortsSequenceParser` (entries + token = siguientes sequenceParams).
- `InnertubeRules` (claves de renderers) publicadas como `adblock-rules/innertube-rules.json` (tipo `innertube` en
  el manifest, versión 2) → se actualizan sin APK si YouTube renombra estructuras.
- `YoutubeRepository` (fachada, aplica `hide_shorts`); semilla de Shorts: primer Short del inicio (con sesión) o de
  la búsqueda `#shorts`.
- `ryd/ReturnYouTubeDislikeClient` (`/votes?videoId=`).
- Tests: `InnertubeParsersTest` (fixtures reales anónimas en `src/test/resources/innertube`), `InnertubeClientTest`,
  `ReturnYouTubeDislikeClientTest`, `InnertubeLiveSmokeTest` (solo con `INNERTUBE_LIVE_TEST=1`; pasó contra YouTube
  real el 16/12/2026: búsqueda+continuación, next+relacionados, 2 páginas de comentarios, Shorts+continuación).
  Total 30 tests. Variables para el proxy del sandbox: `TEST_PROXY_HOST/PORT/USER/PASSWORD`.
- Sin verificar: endpoints con sesión (inicio personalizado, suscripciones) y la API de RYD real (el proxy del
  sandbox no resuelve returnyoutubedislikeapi.com).

### v2-3 — Feeds (HECHO)
- `ui/BackgroundTask<T>`: tarea en segundo plano (pool de 4 hilos) con entrega en el hilo principal y cancelación;
  se usa con subclases con nombre (regla sin lambdas).
- `ui/feed/FeedFragment` (Inicio, Suscripciones, Búsqueda): `SwipeRefreshLayout` morado (pull-to-refresh),
  scroll infinito (umbral 6 filas), cuadrícula 1/2/3 columnas según ancho, esqueleto con pulso
  (`SkeletonPulse`), animación de entrada de filas, estados de vacío/error/login con acción.
- `FeedAdapter`: tarjeta tipo YouTube (`item_video_card`: miniatura 16:9 redondeada con duración/EN DIRECTO,
  avatar circular, título 2 líneas, "canal · vistas · fecha"), estantería de Shorts (`FeedRow.groupIntoRows`
  agrupa los Shorts de cada página donde aparece el primero; tarjetas 9:16 con degradado) y pie de carga.
  Imágenes con Glide (crossfade, avatar circleCrop).
- `ui/search/SearchActivity`: campo de búsqueda redondeado en la toolbar → `FeedFragment(SEARCH)`.
- `MainActivity.startLogin()` público (lo usa el estado "Inicia sesión" del feed).
- `VideoNavigator.openShorts` aún abre el reproductor normal (se cambia en v2-5).
- Tests: `FeedRowTest` (2). Total 32.

### v2-4 — Pantalla de vídeo (HECHO)
- `player/WatchActivity` sustituye a `NativePlayerActivity`. En paralelo: yt-dlp (stream), `loadWatchPage`
  (detalles + relacionados + token comentarios), RYD (votos), SponsorBlock. `VideoNavigator.openVideo` la abre.
- Barra de progreso morada: atributos `played_color/scrubber_color/buffered_color` en el `PlayerView`
  (se propagan al `DefaultTimeBar` del controlador por defecto). Botón de pantalla completa del controlador →
  alterna orientación. Barra superior propia (volver, título, comentarios, info del stream) sincronizada con los
  controles.
- `ui/watch/DoubleTapSeekHandler` (OnTouchListener del PlayerView): toque = mostrar/ocultar controles; doble toque
  en el 38 % izquierdo/derecho = ∓10 s; toques seguidos suman (ventana 650 ms); burbuja morada "« 20 s".
- `WatchLayoutController` (ConstraintSet + transiciones): vertical = vídeo 16:9 + detalles; comentarios suben
  desde abajo sobre los detalles. Horizontal = vídeo a pantalla completa; con comentarios la guía pasa a 0,65 y el
  panel ocupa el 35 % derecho (estilo Twitch, opción B). `configChanges` evita recrear el reproductor al rotar.
- `WatchHeaderAdapter` (título, vistas·fecha, likes/dislikes RYD con `LinearProgressIndicator` animado, canal,
  Comentarios/Descargar/Compartir, descripción desplegable) + `FeedAdapter` de relacionados en `ConcatAdapter`
  con scroll infinito. `CountFormatter` (CompactDecimalFormat).
- `CommentsPanelController` + `CommentsAdapter` (avatar, autor · Creador · fecha, texto, likes, nº respuestas),
  carga perezosa al abrir y paginación. Reutilizable en Shorts.
- Directos: soporte HLS (`media3-exoplayer-hls`, `BestBitrateFormatSelector.selectBestHls`). Test añadido.
- Atrás: cierra comentarios → sale de horizontal → cierra.

### v2-5 — Shorts (HECHO)
- `ui/shorts/ShortsPagerController` (compartido): ViewPager2 vertical, un único ExoPlayer (repeat one) y un único
  `PlayerView` (`view_shorts_player`, texture_view, sin controles) que se mueve al contenedor de la página visible.
  Extracción yt-dlp de la página actual y pre-extracción de las 2 siguientes en un ejecutor de un solo hilo
  (`BackgroundTask.startOn`), para no lanzar varios Python a la vez. Continuación de la secuencia a 3 del final.
  RYD por Short. Comentarios en `BottomSheetDialog` (65 % de alto) reutilizando `CommentsPanelController`
  (token sacado de `loadWatchPage(videoId)`). Toque = pausa/reanuda; compartir y descargar.
- `ShortsPageAdapter`/`ShortItemState`: página a pantalla completa (miniatura hasta el primer fotograma, título,
  @canal de yt-dlp, columna derecha con likes/dislikes RYD, comentarios, compartir, descargar).
- `ShortsFragment` (pestaña; pausa en `onHiddenChanged`) y `ShortsActivity` (desde estanterías: Short pulsado +
  resto de la estantería + secuencia; lista pasada en JSON).
- Arreglo: la resolución de un formato es su lado corto (`StreamFormat.getResolution`), si no los Shorts
  1080x1920 se descartaban con máximo 1080. Test añadido.

### v2-6 — Minijuego y Descargas (HECHO)
- Minijuego **"Caza-anuncios"**: `ui/game/AdSmashGame` (lógica pura, testeada: anuncios que caen, dorados ×5,
  combos hasta ×5 en ventanas de 900 ms, 3 vidas, velocidad/frecuencia crecientes, partículas) +
  `AdSmashGameView` (Canvas, degradados morado/rosa, HUD, récord en SharedPreferences `minigame`).
- `LoadingGameOverlay`: pantalla de carga con el juego. `markReady(acción)`: si no se está jugando se cierra y
  continúa; si hay partida en curso muestra "¡Listo! [Ver]" sin interrumpir. Integrado en `WatchActivity`
  (el player se prepara con playWhenReady=false hasta cerrar el overlay) y en la carga inicial de la pestaña
  Shorts (se cierra al primer fotograma del primer Short, o si su extracción falla).
- Pestaña Descargas (`ui/downloads`): sección "En curso" desde WorkManager (tag `download-all`; el worker publica
  título/id/progreso en `setProgressAsync`) con progreso, cancelar y "Jugar" (`GameDialog` a pantalla completa);
  sección "Descargados" (`DownloadsStore`: MediaStore `Download/YoutuberViewer` en Android 10+, carpeta externa
  de la app en 8-9) con miniatura de fotograma (Glide), duración, tamaño y antigüedad; toque → `OfflinePlayerActivity`
  (barra morada + doble toque), pulsación larga → borrar. Pull-to-refresh.
- Tests: `AdSmashGameTest` (5), `DownloadsStoreTest` (3).

### v2-7 — Ocultar Shorts, limpieza y revisión (HECHO)
- "Desactivar Shorts por completo" (`hide_shorts`): oculta la pestaña, `YoutubeRepository` elimina los Shorts del
  inicio, suscripciones, búsqueda y relacionados; al cambiar el ajuste `MainActivity` recarga las pestañas.
- Eliminado el AdBlock de red/cosmético de la v1 (solo servía para el WebView): `AdBlockEngine`,
  `FilterListParser`, `CosmeticScriptInjector`, listas `youtube-network/cosmetic/scriptlets` y EasyList.
  El sistema de reglas remotas se conserva y se renombra a `rules/RemoteRulesRepository` (`RuleSet`,
  `RulesManifest`, `updates/RemoteRulesUpdateWorker`). Ahora solo transporta `innertube-rules.json`, cuyo
  `adKeys` es el filtro de anuncios. Manifest de reglas versión 3. (Los nombres de trabajos WorkManager y claves
  de preferencias con "adblock" se mantienen para no dejar trabajos huérfanos.)
- Lint: 0 errores. 0 lambdas/referencias a métodos en Java. 34 tests + smoke test real OK (16/12/2026).
- APK arm64 debug ≈ 69 MB.

## Estado v2 y pendientes
- **Verificado aquí**: compilación, tests JVM (parsers con respuestas reales, selector, juego, etc.), smoke test
  real de Innertube sin cuenta (búsqueda, vídeo, relacionados, comentarios, Shorts).
- **Sin verificar (requiere móvil)**: todo lo visual y de reproducción, login de Google y endpoints con cuenta
  (inicio personalizado, suscripciones), RYD real, gestos (doble toque), transiciones de comentarios en
  horizontal, rendimiento de la pre-extracción de Shorts.
- Pendiente del usuario: crear el repo público de reglas y cambiar `AppPreferences.DEFAULT_ADBLOCK_MANIFEST_URL`.
- Ideas: respuestas a comentarios, página de canal, formato Premium HLS (616) con cuenta Premium, reproducción en
  segundo plano / PiP.

### v2-8 — Correcciones tras prueba en dispositivo (HECHO)
1. **Bucle infinito de rotación (crítico)**. Causa raíz (verificada en el bytecode de media3-ui 1.8.0):
   `PlayerView.setFullscreenButtonState()` → `PlayerControlView.updateIsFullscreen()` → notifica a
   `FullscreenButtonClickListener` como si fuera un clic. Se llamaba en cada `onConfigurationChanged` y el listener
   pedía la orientación contraria → nueva rotación → bucle. Arreglo: el listener ignora estados que ya coinciden con
   la orientación actual y usa el parámetro recibido; el icono se sincroniza en `onCreate`.
   `OrientationLockReleaser` (OrientationEventListener) libera el bloqueo de orientación forzado en cuanto el móvil
   se gira físicamente a esa posición (antes quedaba bloqueado para siempre). Test añadido.
2. **Barra inferior mal colocada**: con targetSdk 35, Android 15 obliga a dibujar de borde a borde; la
   BottomNavigationView tenía alto fijo de 80 dp y Material le metía dentro el relleno de la barra de gestos.
   Ahora `activity_main` es LinearLayout (Coordinator + BottomNavigation wrap_content) y `ui/SystemBarsInsetsApplier`
   aplica explícitamente los márgenes (arriba la AppBar, abajo la navegación, laterales la raíz) y consume el evento.
   También en `WatchActivity` (el vídeo quedaba bajo la barra de estado).
3. **Carrusel "Últimas noticias" inundando el feed**: el `richShelfRenderer` se aplanaba. `RendererWalker` ahora
   marca los vídeos de estanterías con título (`InnertubeRules.shelfKeys`, actualizable; manifest v4) con
   `shelfId/shelfTitle`, ignora sus continuaciones internas, y `FeedRow` los agrupa en una fila
   `TYPE_VIDEO_SHELF` (carrusel horizontal con título, `VideoShelfAdapter`, tarjetas de 280 dp). Tarjeta extraída a
   `VideoCardViewHolder` reutilizable. Tests añadidos.

### v2-9 — Minijuego mejorado (HECHO)
- `AdSmashGame` v2: velocidad creciente con el tiempo (+3 %/s) y los puntos (+1,2 %/punto), tope ×3,5, "Nivel"
  visible; frecuencia de aparición proporcional. Tipos: NORMAL (1 pt), GOLDEN (5 pt), **VIRUS** (malo: tocarlo
  quita 1 vida, dejarlo caer no penaliza; su probabilidad crece con la dificultad), **GLITCH** (malo: tocarlo activa
  5 s de "modo errático", los anuncios caen en zigzag), **HEART** (+1 vida, máximo 3; solo aparece si faltan vidas).
  Solo NORMAL/GOLDEN quitan vida al llegar al suelo. Sucesos (`consumeEvents`) para sonido/vibración. Pausa de
  700 ms tras perder para no reiniciar sin querer.
- `HighScoreTable`: top 5 en SharedPreferences `minigame/ad_smash_high_scores` (migra el récord antiguo). HUD con
  récord y aviso "¡NUEVO RÉCORD!"; pantalla final con la tabla y la partida actual resaltada.
- Sonidos: `tools/generate_game_sounds.py` sintetiza WAV originales en `res/raw` (pop, bonus, bad, glitch, life,
  lose, over). `GameSoundPlayer` (SoundPool, USAGE_GAME); el pop sube de tono con el combo. Ajuste
  `game_sounds_enabled`.
- Efectos: temblor de pantalla y destello rojo al perder vida, VIRUS con borde parpadeante, GLITCH con vibración.
- Tests: `AdSmashGameTest` (9, incluye la tabla de récords). Total 44 (43 + smoke test opcional).

### v2-10 — Shorts sin la espera de yt-dlp (HECHO)
- Investigación (16/12/2026, desde el sandbox): `youtubei/v1/player` con cliente **IOS** devuelve 23 formatos con
  URL directa (sin `signatureCipher`) y googlevideo sirve los datos (206, ~0,7 s el primer MB). ANDROID_VR y
  TVHTML5 pedían "confirma que no eres un bot" (posible efecto de la IP del sandbox); WEB devuelve UNPLAYABLE.
- `InnertubeClient.playerWithClient` + `PlayerResponseConverter` (respuesta player → `StreamInfo/StreamFormat`
  de yt-dlp: códecs desde mimeType, bitrates, pista original, DRC, HDR; User-Agent del cliente en las cabeceras).
  `YoutubeRepository.resolveStreamFast`.
- `ShortsPagerController`: vía rápida primero; si falla (p. ej. contenido con restricción) → yt-dlp.
- Cliente configurable remotamente: `fastPlayerClient` en `innertube-rules.json` (incluye `enabled` para
  desactivarlo) → `FastPlayerClientConfig`. Manifest de reglas v5.
- Tests: `PlayerResponseConverterTest` (fixture real anonimizada `player_ios.json`), smoke test con la vía rápida.

### v2-11 — Calidad manual y modo conexión lenta (HECHO)
- `player/PlaybackSession` (singleton): reproductor de vídeos compartido (sobrevive a la pantalla; base del
  mini-reproductor), `StreamQualityController`, bajada automática por cortes y SponsorBlock (`SegmentSkipController`
  movido a la sesión). `WatchActivity` lo usa; de momento cierra la sesión al terminar.
- `StreamQualityController` (puro, testeado): calidad automática hasta un máximo, elección manual
  (`chooseResolution`), `downgradeAfterRebuffering` (solo en automática). `BestBitrateFormatSelector
  .listSelectableResolutions`.
- Botón de calidad (icono `ic_tune`) en la barra superior del reproductor → diálogo "Automática (hasta Xp)" +
  resoluciones reproducibles; el cambio conserva posición y estado.
- Modo conexión lenta (`connection_mode`: auto/always/off, por defecto auto): `ConnectionPolicy` (lenta si
  Android estima < 5 Mbit/s de bajada) → calidad automática máx. 480p y `PlayerFactory` con búfer grande (30-120 s,
  10 s para reanudar tras corte). `RebufferDetector`: 2 cortes en 60 s (sin contar los saltos del usuario) → baja
  un escalón con aviso. También aplicado a Shorts (máx. 480p y búfer).
- Tests: `StreamQualityControllerTest`, `RebufferDetectorTest`.

### v2-12 — Mini-reproductor (HECHO)
- `WatchActivity` ya no cierra la sesión al salir: el vídeo sigue en el mini-reproductor (solo se cierra si no
  llegó a cargarse o falló). `launchMode=singleTop` + `onNewIntent`: los relacionados se abren en la misma pantalla.
  `openVideo()`: si `PlaybackSession.hasStreamFor(id)` reutiliza reproductor, calidad y SponsorBlock sin extraer de
  nuevo; si no, `startNewVideo` + extracción. `attachToSessionPlayer()` reengancha la vista si la sesión recreó el
  reproductor (cambio a conexión lenta).
- `ui/MiniPlayerController` + `view_mini_player` (entre el contenido y la barra inferior de `MainActivity`): vídeo
  (texture_view), título, canal, reproducir/pausa, cerrar y progreso morado; tocar → vuelve al vídeo.
  Se conecta en `onResume` y suelta el reproductor en `onPause` (lo toma la pantalla del vídeo).
- Pausa automática: `YoutuberViewerApplication.BackgroundPlaybackPauser` (al no quedar pantallas visibles de la app),
  y al reproducir Shorts o vídeos descargados.

### v2-13 — Más espacio para el minijuego (HECHO)
- Al empezar una partida en la pantalla del vídeo (vertical), `WatchLayoutController.setGameExpanded(true)` cambia
  la proporción del área del vídeo de `H,16:9` a `H,1:1` con transición; los detalles siguen debajo y desplazables.
  Vuelve a 16:9 cuando se cierra la pantalla de carga (`LoadingGameOverlay.Listener.onOverlayClosed`: listo,
  error, cambio de vídeo). En horizontal no cambia (ya ocupa toda la pantalla).
- `AdSmashGameView.GameStartListener` avisa del inicio de partida.
- Estado: 53 tests + smoke test opcional, lint 0 errores, 0 lambdas.

### v2-14 — Método de reproducción rápido para vídeos (HECHO)
- Medido (16/12/2026): el cliente IOS responde en 0,2-0,3 s y ofrece vídeos normales hasta 2160p (VP9 y H.264);
  sin anuncios porque el stream llega directo. Se eligió esto en lugar de reproductor web + AdBlock (decisión del
  usuario).
- Ajuste `playback_method` ("ytdlp" por defecto, o "fast"). `WatchActivity.StreamExtractionTask`: con "fast" usa
  `YoutubeRepository.resolveStreamFast` y, si falla (restricción de edad, miembros, cliente bloqueado), yt-dlp.
  Mismo reproductor (calidad manual, mini-reproductor, SponsorBlock). Las descargas siguen usando yt-dlp.
- Limitación: la vía rápida es anónima (no usa la sesión), por eso los vídeos de cuenta caen a yt-dlp.
- `PlayerResponseConverter` añade la lista HLS maestra (`hlsManifestUrl`) como formato de respaldo → directos
  también por la vía rápida. Test añadido. Total 54 tests + smoke test opcional.

### v2-15 — ERROR_CODE_IO_BAD_HTTP_STATUS con el método rápido (MITIGADO, causa raíz pendiente)
- Síntoma (dispositivo del usuario): con `playback_method=fast` el reproductor falla con error HTTP.
- No reproducible desde el sandbox: con las mismas URLs del cliente IOS, vídeo (itag 137) y audio (140) responden
  200/206 con rango cerrado, abierto (`bytes=0-`, como ExoPlayer) y sin rango.
- Hipótesis (sin confirmar): (1) YouTube exige un PO token (GVS) a la IP/dispositivo del usuario para las URLs https
  del cliente IOS; (2) desajuste IPv4/IPv6 entre la petición a Innertube (OkHttp) y la descarga (ExoPlayer), ya que
  la URL va ligada a la IP (`ip=`).
- Mitigación: `StreamInfo.resolvedByFastPath`; si un stream de la vía rápida falla con error HTTP, `WatchActivity` y
  `ShortsPagerController` vuelven a obtenerlo con yt-dlp desde la misma posición. `FastPathHealth`: tras 2 fallos se
  desactiva la vía rápida hasta reiniciar la app. `PlaybackErrors.describe` añade el código HTTP al mensaje y al log
  (etiquetas `WatchActivity` / `ShortsPager`).
- Siguiente paso: pedir al usuario el log con el código HTTP; si es 403 en todos los vídeos, probar el manifiesto HLS
  del cliente IOS (no requiere PO token según yt-dlp) o fijar la familia de IP de ambas peticiones.

### v2-16 — Toque en el reproductor no ocultaba los controles (HECHO)
- Causa (verificada en el bytecode de media3-ui 1.8.0): `PlayerView.performClick()` llama a
  `toggleControllerVisibility()`. `DoubleTapSeekHandler` llamaba a `performClick()` en cada `ACTION_UP` y además
  alternaba en `onSingleTapConfirmed` → doble alternancia por toque (se ocultaban y volvían a mostrarse).
- Arreglo: un único punto, `toggleControls()` → `playerView.performClick()` (alterna + accesibilidad); se quitó la
  llamada en `ACTION_UP`. Afecta también al reproductor sin conexión.
- Usuario informa (vía rápida): el error HTTP ocurre en el primer vídeo tras abrir la app y los siguientes funcionan;
  la recuperación automática a yt-dlp lo cubre. Causa raíz aún sin datos (pendiente el código HTTP del log).

### v2-17 — Subtítulos (HECHO)
- Comprobado (16/12/2026): las pistas de `captions.playerCaptionsTracklistRenderer.captionTracks` del cliente IOS se
  descargan en WebVTT con `&fmt=vtt` (HTTP 200). La traducción (`&tlang=xx`) devolvió 429 desde el sandbox (límite
  anti-bots, probablemente por la IP); por eso los subtítulos se descargan antes de aplicarlos.
- Modelo: `StreamInfo.subtitles` / `automaticCaptions` (formato de yt-dlp, `SubtitleTrack`). `PlayerResponseConverter
  .addCaptions` traduce las pistas de la vía rápida a ese formato (asr → automático "-orig") y añade la traducción
  automática al idioma del dispositivo si no hay pista en él.
- `SubtitleOptionsBuilder` (testeado): manuales primero (idioma del dispositivo arriba) y automáticos solo en el
  idioma original y en el del dispositivo; solo WebVTT.
- `SubtitleDownloader`: descarga a `cache/subtitles` y valida la cabecera WEBVTT; si falla, solo se avisa (un
  subtítulo cargado por ExoPlayer que fallase pararía la reproducción).
- `StreamMediaSourceFactory.create(streams, subtitleFile, lang)` fusiona un `SingleSampleMediaSource` (FileDataSource)
  marcado como pista por defecto. `PlaybackSession.setSubtitle` lo aplica sin perder la posición, activa/desactiva
  las pistas de texto y recuerda el idioma para los siguientes vídeos de la sesión.
- Botón CC (`ic_subtitles`) en la barra superior del reproductor → diálogo "Desactivados" + opciones.
- Tests: `SubtitleOptionsBuilderTest` (2). Total 58 + smoke test opcional.

### v2-18 — Feed fresco, comentarios (respuestas y publicar), subtítulos y likes (HECHO)
1. **Recargar el Inicio repetía vídeos**: `RecommendationHistory` (≤800 ids) registra lo mostrado; al recargar,
   `YoutubeRepository.loadFreshHomeFeed` descarta recomendaciones ya vistas (Shorts y estanterías se mantienen) y pide
   hasta 4 páginas hasta reunir 10 nuevas; si quedan <3, muestra la primera página tal cual. Tests.
2. **Comentarios**: estructura real de respuestas (16/12/2026): items `commentViewModel` sueltos + botón "Mostrar más
   respuestas" (fixture `replies.json`). `CommentsParser`: `repliesContinuationToken` del hilo, `isReply`,
   `createCommentParams` (búsqueda genérica; solo llega con sesión). `CommentsAdapter` reescrito con hilos
   desplegables (sangría, "▾ N respuestas", "Mostrar más respuestas"). Publicar: campo en el panel (solo con sesión y
   parámetro) → `InnertubeClient.createComment` (`comment/create_comment`) → se inserta arriba como "Tú".
   **Publicar no está probado** (requiere cuenta; el sandbox no tiene).
3. **Subtítulos → ERROR_CODE_FAILED_RUNTIME_CHECK**: verificado en el bytecode de media3 1.8: el `TextRenderer` no
   decodifica WebVTT en bruto ("Legacy decoding is disabled…"). Ahora el subtítulo se carga con `ProgressiveMediaSource`
   + `SubtitleExtractor(DefaultSubtitleParserFactory)` (cues durante la extracción), como DefaultMediaSourceFactory.
4. **Likes/dislikes**: el sandbox no resuelve returnyoutubedislikeapi.com, causa no confirmada. Se envía User-Agent de
   navegador + Accept JSON (posible bloqueo de Cloudflare al UA de OkHttp); el log incluye el código HTTP. Respaldo:
   `WatchPage.likeCountText` (likes de YouTube, `likeButtonViewModel`), mostrado si RYD falla.

### v2-19 — Shorts con precarga real (HECHO)
- `ShortsPagerController` usa `DefaultPreloadManager` de media3 1.8 (API verificada con javap): el reproductor y el
  gestor se crean con el mismo `DefaultPreloadManager.Builder` (comparten búfer/ancho de banda/selector).
  `ShortsPreloadControl` (TargetPreloadStatusControl): los N siguientes → `specifiedRangeLoaded(3000 ms)`, el anterior
  → `SOURCE_PREPARED`, el resto nada. Cada Short con stream se registra (`preloadManager.add(source, índice)`), al
  cambiar de página `setCurrentPlayingIndex` + `invalidate`, y se reproduce con `getMediaSource(clave)`. Los que quedan
  a más de 2 por detrás se liberan (`remove`). Al cambiar a un Short sin stream se detiene el anterior.
- N configurable: ajuste `shorts_preload_count` (1/3/5, por defecto 3; 1 en conexión lenta). Depende de "Desactivar
  Shorts" (con `disableDependentsState`).
- `PlayerFactory.createLoadControl` (compartido por vídeos y Shorts).
- "Los Shorts se cargan como vídeos normales": los que llegan en `lockupViewModel`/`videoRenderer` y solo se distinguen
  por `reelWatchEndpoint` ahora se marcan como Shorts (con sequenceParams) → abren el reproductor vertical. Los enlaces
  compartidos `/shorts/ID` también (`VideoNavigator.openSingleShort`). Test añadido; smoke test real OK.

### v2-20 — Diagnóstico con logs del usuario: 403 de la vía rápida y RYD bloqueado por DNS (HECHO, sin verificar en móvil)
- Log del usuario: vía rápida → `HTTP 403` en googlevideo. RYD → `returnyoutubedislikeapi.com/0.0.0.0`: el DNS del
  dispositivo/red bloquea el dominio (DoH de Cloudflare lo resuelve bien: 188.114.96.5 / 188.114.97.5).
- `network/Ipv4PreferringDns` + `HttpClients.fastPathClient()`: la petición player de la vía rápida y la descarga de sus
  streams (`OkHttpDataSource`, media3-datasource-okhttp) usan el mismo cliente solo-IPv4 (la URL va ligada a la IP,
  equivalente a `yt-dlp --force-ipv4`). Los streams de yt-dlp siguen con DefaultHttpDataSource.
  `SelectedStreams.isFromFastPath` decide qué fuente usar.
- Respaldo HLS (WatchActivity): si los formatos directos de la vía rápida dan error HTTP, se reintenta con su
  `hlsManifestUrl` (`StreamInfo.copyWithOnlyHls`) antes de caer a yt-dlp. El log indica si la URL estaba ligada a
  IPv4 o IPv6 (`StreamFormat.describeBoundIpFamily`).
- RYD: `BlockedDomainFallbackDns` (si el sistema devuelve 0.0.0.0/::, resuelve con DNS sobre HTTPS de Cloudflare,
  okhttp-dnsoverhttps) vía `HttpClients.blockedDomainResistantClient()`. Solo para ese dominio.
- PENDIENTE: respaldo HLS en Shorts; tests unitarios de `Ipv4PreferringDns`, `BlockedDomainFallbackDns` y
  `copyWithOnlyHls`; lint; prueba en dispositivo (pedir log nuevo con "URL ligada a …").

### v2-21 — Regresar al feed directamente (HECHO)
- La flecha de la pantalla del vídeo (`ClickAction.BACK`) llama a `WatchActivity.closeVideo()` y sale al feed siempre,
  aunque haya comentarios abiertos o se esté en pantalla completa. Antes delegaba en el gesto atrás, que deshacía pasos.
- Gesto/botón atrás del sistema (`WatchBackPressedCallback`): cierra los comentarios si están abiertos; si no, sale.
  Ya no quita primero la pantalla completa (decisión del usuario).

### v2-22 — Responder a comentarios (HECHO, envío sin probar con cuenta)
- `CommentsParser` indexa también `engagementToolbarSurfaceEntityPayload` (por `entityKey`) y, siguiendo el
  `toolbarSurfaceKey` del `commentViewModel`, guarda `CommentItem.createReplyParams` (búsqueda de
  `createReplyParams` dentro de `replyCommand`). Sin sesión ese comando es un modal de "Inicia sesión" → null.
- `InnertubeClient.createCommentReply` (`comment/create_comment_reply`, cuerpo `createReplyParams` + `commentText`) y
  `YoutubeRepository.postReply` (validación común `ensureActionSucceeded`).
- UI: botón "Responder" en cada comentario/respuesta (con sesión y parámetro). Al pulsarlo el panel entra en modo
  respuesta (barra "Respondiendo a @autor ✕", pista distinta, teclado). La respuesta publicada aparece como "Tú" al
  principio del hilo (`CommentsAdapter.insertReply`, lista `postedReplies`), que se despliega y pide las respuestas
  del servidor si aún no se habían pedido. Si falla, Toast y el texto se conserva.
- Test con JSON sintético de usuario con sesión (`replyParamsAreReadFromTheCommentToolbarOnlyWhenLoggedIn`).
- PENDIENTE: que el usuario confirme en el móvil que la respuesta se publica (el sandbox no tiene cuenta).

### v2-23 — Botón de suscribirse (HECHO, envío sin probar con cuenta)
- `WatchPageParser.readSubscription`: de `videoSecondaryInfoRenderer.subscribeButton` (búsqueda recursiva, vale para
  `subscribeButtonRenderer` y `subscribeButtonViewModel`) lee `subscribed`, `params` de `subscribeEndpoint` y de
  `unsubscribeEndpoint`. Nuevos campos de `WatchPage`: `isSubscribed`, `subscribeParams`, `unsubscribeParams`.
  Test con `next.json`.
- `InnertubeClient.subscribe/unsubscribe` (`subscription/subscribe|unsubscribe`, cuerpo `channelIds` + `params`) y
  `YoutubeRepository.setSubscribed(page, bool)`.
- `WatchHeaderAdapter`: `MaterialButton` `watch_subscribe_button` en la fila del canal ("Suscribirse" morado /
  "Suscrito" tonal). `WatchActivity.onSubscribeButtonClicked`: sin sesión → Toast; anular → diálogo de confirmación;
  cambio optimista con `SubscriptionTask`, que lo deshace si YouTube falla.
- PENDIENTE: confirmar en el móvil con cuenta. Botón solo en la pantalla de vídeo (no en Shorts).

### v2-24 — Marco de minijuegos, selector y ajuste (HECHO)
- Paquete `ui/game/core/`, sin dependencias de Android en la lógica (testeable en la JVM):
  - `MiniGame`: `setArea`, `start`, `update(delta)` y `onPointerDown/Move/Up`. Además: puntos, fin, partículas,
    eventos, vidas, tiempo y combo.
  - `TimedMiniGame`: partidas contra reloj, con `penalize(ms)`.
  - `GameEvent`: POSITIVE, BONUS, NEGATIVE, LIFE_GAINED, SPECIAL, TONE y GAME_OVER. `GameSoundPlayer.play(event, combo)`
    los traduce a sonidos.
  - `ParticleSystem`, `GamePalette`, `GameRect`, `MiniGameRenderer` y `GamePainter`. `GamePainter` dibuja bloques con
    brillo, bolas, texto, arcos y botones con un estilo común.
- `MiniGameHostView` sustituye a `AdSmashGameView` (borrado):
  - Pantallas: presentación (nombre, cómo se juega, "Otro juego"), partida con marcador (puntos, récord, barra de
    tiempo, corazones) y fin (top 5 por juego, "Repetir"/"Otro juego").
  - Temblor y destello rojo en los fallos.
  - Récords en las SharedPreferences "minigame" con la clave `high_scores_<id>`. Ad Smash conserva
    `ad_smash_high_scores` y se migra el récord antiguo.
- `MiniGameCatalog`: 17 definiciones, cuyo orden es el de `arrays.xml`. Lo comprueba `MiniGameCatalogTest`.
  `MiniGameRenderers` hace la correspondencia juego → renderer.
- `MiniGameSelector`: con el ajuste en "random" elige al azar sin repetir el último (`last_game_id`); si no, juega el
  fijado.
- Ajuste: `ListPreference` `minigame_choice` ("Aleatorio" + 17 juegos), leído con `AppPreferences.getMinigameChoice()`.

### v2-25 — 16 minijuegos nuevos inspirados en Playus (HECHO)
Lista de origen: playustrucos.me/juegos.html. La mecánica está inspirada en esos juegos; los nombres y el arte son
propios. Cada juego tiene `XxxGame` (lógica) y `XxxRenderer` en `ui/game/games/`:

| id | Nombre | Mecánica |
|---|---|---|
| tower | Torre | Soltar bloques que van y vienen; lo que sobresale se recorta. |
| flap | Aleteo | Tocar para volar entre columnas. |
| bounce | Rebote | Arrastrar la pelota para que bote en la línea roja (cadena 1, 2, 3…); 3 botes fuera y se acaba. |
| slicer | Cortes | Deslizar para cortar cubos; los negros quitan vida. 60 s y 3 vidas. |
| zigzag | Zigzag | Tocar para cambiar de dirección y seguir el camino. |
| knives | Cuchillos | Clavar cuchillos en un tronco que gira; niveles con giros distintos. |
| snake | Serpiente | La serpiente clásica, girando con gestos. |
| keys | Teclas | Tocar las teclas oscuras que bajan; tocar una vacía o dejar escapar una acaba la partida. |
| keepup | Toques | Mantener la pelota en el aire tocándola. |
| react | Reflejos | 5 rondas: tocar cuando el círculo se ponga verde (700 − ms puntos). |
| maths | Cálculo rápido | ¿Operación correcta? Sí/No; 60 s; un fallo resta 3 s. |
| colormem | Memoria de colores | Repetir la secuencia de 4 colores; 5 s como máximo entre toques. |
| colorreflex | Reflejo de color | Tocar el color que dice la palabra, no el de la tinta; 60 s; un fallo resta 2 s. |
| count | Cuenta | 10 rondas: contar los círculos morados (con dorados que despistan); 6 s para responder. |
| pairs | Parejas | Encontrar parejas de cartas; 60 s; al completar el tablero se reparte otro. |
| ontime | Al centro | Tocar con la aguja en la zona; 3 vidas; dejar pasar la zona 3 veces quita una vida. |

Ninguna partida se queda esperando sin fin, salvo Torre: allí el bloque sigue moviéndose hasta que se toca, como en el
original. Tests de lógica en `app/src/test/.../ui/game/games/<Juego>Test.java`, con `GameTestSupport` (área de
1000×1000 y fotogramas de 16 ms). Los ganchos de test son package-private.

### v2-26 — Revisión visual con capturas en Robolectric (HECHO)
- Este equipo no tiene `/dev/kvm`, así que no se puede usar el emulador. Los juegos se dibujan con Robolectric
  (`@GraphicsMode(NATIVE)`) y unos bots los juegan.
- Test: `MiniGameScreenshotTest` y bots en `MiniGameBot`. Solo se ejecuta con la variable de entorno:
  `MINIGAME_SCREENSHOTS=1 [MINIGAME_SCREENSHOTS_ONLY=id1,id2] gradle :app:testDebugUnitTest --tests '*MiniGameScreenshotTest*'`
  → `app/build/minigame-screenshots/<id>_{0_intro_16x9,1_intro_landscape,2_intro_square,3_playing,4_game_over}.png`.
  El sufijo `_TIMEOUT` indica que la partida no acabó en 75 s. Antes de cada pasada hay que vaciar la carpeta: los
  PNG antiguos no se borran solos.
- Requisitos del entorno:
  - Variable `TEST_JVM_USER_HOME=$PWD/.robolectric-home`. `build.gradle.kts` la convierte en `user.home` y
    `java.io.tmpdir` de la JVM de test.
  - El jar `android-all-instrumented-15-robolectric-12650502-i7` se descargó a mano (con curl) en
    `.robolectric-home/.m2/repository/...`, porque el proxy devuelve 407 a la descarga de Robolectric.
  - `.robolectric-home/` está en `.gitignore`.
- Correcciones salidas de la revisión:
  - Transparencia heredada en los degradados.
  - Pausa entre niveles de Cuchillos: no avanzaba de nivel y dejaba la pantalla vacía; ahora el tronco se rompe en
    trozos y aparece "¡Nivel N superado!".
  - Las vidas y el tiempo se solapaban en el marcador.
  - Se añadieron tiempos límite a Memoria de colores, Cuenta y Al centro.
- PENDIENTE: probar en el móvil la sensación de juego (velocidad, tamaño de los toques).

### v2-27 — Modo sin conexión (HECHO, sin probar en el móvil)
Decisiones del usuario:
- Desactivado por defecto.
- Solo con Wi-Fi y solo mientras la app está abierta.
- Hasta 150 vídeos de cualquier duración, sin tope de GB.
- Con la caché llena se sustituye el más antiguo; cada vídeo caduca a los 30 días.

Paquete `offline/`:
- `OfflineModeScheduler` (instalado en `YoutuberViewerApplication`):
  - Cuenta las actividades visibles para saber si la app está abierta. Mientras lo está y el ajuste
    `offline_mode_enabled` está activo, encola cada 5-10 min al azar el trabajo único `offline-cache-download`
    (`ExistingWorkPolicy.KEEP`, red `UNMETERED`, almacenamiento y batería no bajos).
  - El momento de la siguiente descarga se guarda en las SharedPreferences `offline_mode_state`.
  - Al activar el ajuste descarga uno enseguida; al desactivarlo cancela lo pendiente (los vídeos se quedan hasta
    que caducan o se borran).
- `OfflineCacheWorker`:
  1. Sale sin hacer nada si el modo está desactivado o la app ya no está abierta (la tarea pudo esperar al Wi-Fi).
  2. Limpia lo caducado y exige 1,5 GB libres en el dispositivo.
  3. Elige el vídeo, pasa a primer plano con una notificación de importancia mínima (canal `offline_cache`) y lo
     descarga con yt-dlp: `-f bv*[height<=480]+ba/b[height<=480]/wv*+ba/w -S res:480,vcodec:<mejor HW>`, unido
     con ffmpeg en mp4/mkv.
  4. Hace sitio, mueve el fichero a la caché y descarga la miniatura con OkHttp.
  - Los errores devuelven `success`: no se reintenta, y la siguiente vuelta prueba otro vídeo.
- `OfflineCandidateSource` y `OfflineCandidateSelector`: de dónde sale el vídeo.
  - Con sesión: del Inicio (`loadFreshHomeFeed`).
  - Sin sesión: de los relacionados de un vídeo ya guardado (la mitad de las veces) o de la búsqueda de un tema
    general al azar.
  - Se descartan Shorts, directos, vídeos sin duración y los ya guardados.
- `OfflineCacheStore`: guarda en `files/offline_cache/{videos,thumbnails,index.json}`, con índice JSON (Gson)
  escrito de forma atómica y métodos sincronizados. `OfflineCachePolicy` contiene las reglas (150, 30 días, 480p,
  5-10 min), en Java puro.
- Feed (`FeedFragment`):
  - Si `ConnectivityStatus.isOnline` es falso (red sin `VALIDATED`), o la conexión cae durante la carga, Inicio y
    Suscripciones muestran los vídeos guardados (`OfflineFeedItems`) con el aviso `feed_offline_banner` ("Sin
    conexión · Mostrando N vídeos guardados…").
  - Con el modo desactivado, o sin vídeos guardados, se muestra un mensaje explicativo.
  - `NetworkReturnWatcher` recarga el feed normal en cuanto vuelve la conexión.
  - Las tarjetas guardadas tienen `VideoItem.localVideoPath` y se abren en `OfflinePlayerActivity`.
- Ajustes: categoría "Modo sin conexión", con el interruptor y "Vídeos guardados" (N de 150 · tamaño; al tocarlo
  pide confirmación y los borra) mediante `OfflineCachePreferenceController`.
- `HardwareCodecSupport.getYtDlpCodecSortValue()` lo comparten esta descarga y la de `VideoDownloadWorker`.
- Tests: `OfflineCachePolicyTest`, `OfflineCandidateSelectorTest`, `OfflineCacheStoreTest`.
- PENDIENTE: probar en el móvil con Wi-Fi (que se descarguen vídeos, la notificación y el espacio) y en modo avión
  (feed guardado, aviso y vuelta automática).

### v2-28 — Modo sin conexión: descarga en segundo plano opcional (HECHO, sin probar en el móvil)
- Ajuste `offline_background_download`, "Descargar también en segundo plano": desactivado por defecto y dependiente
  de `offline_mode_enabled`.
- Al salir de la app (`OfflineModeScheduler.onAppBackground`), si está activo, se encola la cadena única
  `offline-cache-background` (KEEP). Empieza cuando tocaba la siguiente descarga (`next_download_at`).
- Cada worker de la cadena (dato de entrada `background_chain`) programa al terminar el siguiente con
  `scheduleNextBackgroundDownload`: espera de 5-10 min al azar y `APPEND_OR_REPLACE`, que lo añade detrás de sí
  mismo para no cancelarse.
- Con la app abierta la cadena se detiene (el worker sale sin reprogramar) y manda el temporizador de primer plano.
- Un `ReentrantLock` estático en `OfflineCacheWorker` evita dos descargas simultáneas.
- Al desactivar el ajuste se cancela la cadena; al desactivar el modo, todo.
- Limitaciones de Android:
  - En reposo (Doze) las descargas pueden espaciarse más de 10 min.
  - Desde Android 12 puede no permitirse pasar a primer plano desde segundo plano. En ese caso la descarga sigue sin
    notificación, pero el sistema la corta a los 10 min y se prueba otro vídeo en la siguiente vuelta.
