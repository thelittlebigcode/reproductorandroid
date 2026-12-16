package app.tocata

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import java.util.concurrent.Callable
import java.util.concurrent.Executors

const val CMD_STATE = "tocata.state"
const val CMD_EQ_SET = "tocata.eq_set"
const val CMD_SLEEP = "tocata.sleep"

/** Servicio que reproduce en segundo plano, con notificación y controles en la pantalla de bloqueo. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private var eq: Equalizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var sleepEnd = 0L
    private val sleepRunnable = Runnable {
        player.pause()
        sleepEnd = 0L
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                setupEq(audioSessionId)
            }
        })
        setupEq(player.audioSessionId)

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setCallback(Callback())
            .setBitmapLoader(ArtBitmapLoader(this))
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(sleepRunnable)
        eq?.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    // ---------- Ecualizador ----------

    private fun setupEq(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        try {
            eq?.release()
            val e = Equalizer(0, sessionId)
            val sp = getSharedPreferences("tocata_eq", Context.MODE_PRIVATE)
            val saved = sp.getString("levels", null)?.split(",")?.mapNotNull { it.toIntOrNull() }
            if (saved != null && saved.size == e.numberOfBands.toInt()) {
                saved.forEachIndexed { i, l -> e.setBandLevel(i.toShort(), l.toShort()) }
            }
            e.setEnabled(sp.getBoolean("enabled", false))
            eq = e
        } catch (_: Throwable) {
            eq = null
        }
    }

    private fun applyEq(levels: IntArray, enabled: Boolean) {
        val e = eq ?: return
        try {
            val n = e.numberOfBands.toInt()
            for (i in 0 until minOf(n, levels.size)) e.setBandLevel(i.toShort(), levels[i].toShort())
            e.setEnabled(enabled)
            getSharedPreferences("tocata_eq", Context.MODE_PRIVATE).edit()
                .putString("levels", levels.joinToString(","))
                .putBoolean("enabled", enabled)
                .apply()
        } catch (_: Throwable) {
        }
    }

    private fun stateBundle(): Bundle {
        val b = Bundle()
        val e = eq
        b.putBoolean("available", e != null)
        if (e != null) {
            try {
                val n = e.numberOfBands.toInt()
                val range = e.bandLevelRange
                b.putInt("min", range[0].toInt())
                b.putInt("max", range[1].toInt())
                b.putIntArray("freqs", IntArray(n) { e.getCenterFreq(it.toShort()) / 1000 })
                b.putIntArray("levels", IntArray(n) { e.getBandLevel(it.toShort()).toInt() })
                b.putBoolean("enabled", e.enabled)
            } catch (_: Throwable) {
                b.putBoolean("available", false)
            }
        }
        b.putLong("sleepEnd", sleepEnd)
        return b
    }

    private fun setSleep(minutes: Int) {
        handler.removeCallbacks(sleepRunnable)
        if (minutes > 0) {
            sleepEnd = System.currentTimeMillis() + minutes * 60_000L
            handler.postDelayed(sleepRunnable, minutes * 60_000L)
        } else {
            sleepEnd = 0L
        }
    }

    // ---------- Sesión ----------

    private inner class Callback : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_STATE, Bundle.EMPTY))
                .add(SessionCommand(CMD_EQ_SET, Bundle.EMPTY))
                .add(SessionCommand(CMD_SLEEP, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
                if (uri != null) item.buildUpon().setUri(uri).build() else item
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_EQ_SET -> applyEq(
                    args.getIntArray("levels") ?: IntArray(0),
                    args.getBoolean("enabled", false)
                )
                CMD_SLEEP -> setSleep(args.getInt("minutes", 0))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, stateBundle()))
        }
    }
}

/** Entrega la carátula de cada pista a la notificación y a la pantalla de bloqueo. */
@OptIn(UnstableApi::class)
class ArtBitmapLoader(private val ctx: Context) : BitmapLoader {
    private val executor = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        executor.submit(Callable {
            BitmapFactory.decodeByteArray(data, 0, data.size) ?: throw IllegalStateException("No se pudo leer la imagen")
        })

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        executor.submit(Callable {
            ArtLoader.loadUri(ctx, uri, 512) ?: throw IllegalStateException("Sin carátula")
        })
}
