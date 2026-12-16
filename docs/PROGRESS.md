# YoutuberViewer — Registro de progreso

Documento de traspaso entre sesiones. Cada fase añade su resumen al final.

## Objetivo
App Android (Java + XML Views, sin lambdas — ver `AGENTS.md`) que envuelve m.youtube.com y añade:
AdBlock integrado, reproductor nativo con el formato 1080p de mayor bitrate (vía yt-dlp),
SponsorBlock y descargas. AdBlock y yt-dlp se actualizan en tiempo de ejecución sin publicar APK.

Plan completo: arquitectura híbrida (WebView para navegar + reproductor Media3 alimentado por yt-dlp),
desactivable en Ajustes.

## Entorno
- Esta máquina NO tiene Android SDK ni Gradle instalados: el código no se ha podido compilar aquí.
  Para compilar: instalar Android SDK (platform 36, build-tools), crear `local.properties` con `sdk.dir`,
  generar el wrapper con `gradle wrapper --gradle-version 9.2.1` y ejecutar `./gradlew assembleDebug`.
- JDK del sistema: 25. Gradle 9.2.1 lo soporta; AGP declarado: 8.13.0 (subir a 9.x si da problemas con Gradle 9).

## Fases
1. Esqueleto — HECHO
2. AdBlock — pendiente
3. yt-dlp + runtime JS — pendiente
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
