# Tocata — reproductor de música minimalista para Android

Lee tu música (mp3, wav, m4a, flac, ogg… y mp4) de todas las carpetas del teléfono, con carátulas,
listas propias, favoritos, recientes, cola, ecualizador, velocidad, temporizador de apagado y
reproducción en segundo plano con controles en la pantalla de bloqueo.

## Obtener el APK sin instalar nada (GitHub Actions)

1. Crea un repositorio vacío en github.com y sube el contenido de esta carpeta (rama `main`).
2. Abre la pestaña **Actions** → **Build APK** → espera ~5 min (o pulsa **Run workflow**).
3. Entra en la ejecución terminada y descarga el artefacto **Tocata-apk** (contiene `app-debug.apk`).
4. Pásalo al teléfono, ábrelo y permite "instalar apps de orígenes desconocidos" cuando Android lo pida.

## Compilar con Android Studio

Abre la carpeta con Android Studio (Koala o superior) → espera la sincronización de Gradle →
**Build ▸ Build APK(s)**. El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Estructura

- `MediaRepository.kt` lee MediaStore (audio y, opcionalmente, video mp4).
- `PlaybackService.kt` motor Media3/ExoPlayer, notificación, ecualizador y temporizador.
- `PlayerViewModel.kt` estado de la app, listas, favoritos y recientes.
- `Screens.kt`, `NowPlaying.kt`, `Components.kt`, `Theme.kt` interfaz Jetpack Compose.
