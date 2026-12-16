package app.tocata

import android.app.Application
import android.content.ComponentName
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class EqState(val min: Int, val max: Int, val freqs: List<Int>, val levels: List<Int>, val enabled: Boolean)

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val appCtx: Application = app
    private val store = Store(app)
    private var controller: MediaController? = null
    private var lastRecorded: String? = null

    // ---- Biblioteca ----
    var songs by mutableStateOf<List<Song>>(emptyList()); private set
    var albums by mutableStateOf<List<Album>>(emptyList()); private set
    var folders by mutableStateOf<List<FolderGroup>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var loaded by mutableStateOf(false); private set
    @set:JvmName("_setIncludeVideo")
    var includeVideo by mutableStateOf(store.includeVideo); private set
    private var byKey by mutableStateOf<Map<String, Song>>(emptyMap())

    // ---- Listas ----
    var playlists by mutableStateOf(store.loadPlaylists()); private set
    var recents by mutableStateOf(store.loadRecents()); private set
    var favs by mutableStateOf(store.loadFavs()); private set

    // ---- Reproducción ----
    var current by mutableStateOf<Song?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    @set:JvmName("_setSpeed")
    var speed by mutableFloatStateOf(1f); private set
    var queue by mutableStateOf<List<Song>>(emptyList()); private set
    var queueIndex by mutableIntStateOf(0); private set
    var sleepEnd by mutableLongStateOf(0L); private set
    var eq by mutableStateOf<EqState?>(null); private set

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                attach(future.get())
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (true) {
                delay(400)
                val c = controller
                if (c != null && c.isPlaying) positionMs = c.currentPosition
            }
        }
    }

    private fun attach(c: MediaController) {
        controller = c
        c.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                refreshPlayer()
                if (events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED)) refreshState()
            }
        })
        refreshPlayer()
        refreshState()
    }

    // ---------- Biblioteca ----------

    fun reload() {
        viewModelScope.launch {
            loading = true
            val withVideo = includeVideo
            val list = withContext(Dispatchers.IO) { MediaRepository.load(appCtx, withVideo) }
            setLibrary(list)
            loading = false
            loaded = true
        }
    }

    fun setIncludeVideo(value: Boolean) {
        includeVideo = value
        store.includeVideo = value
        reload()
    }

    private fun setLibrary(list: List<Song>) {
        songs = list.sortedBy { it.title.lowercase() }
        albums = list.filter { !it.isVideo && it.albumId > 0 }
            .groupBy { it.albumId }
            .map { (id, l) ->
                val artists = l.map { it.artist }.distinct()
                Album(id, l.first().album, if (artists.size == 1) artists[0] else "Varios artistas", l.sortedBy { it.title.lowercase() })
            }
            .sortedBy { it.name.lowercase() }
        folders = list.groupBy { it.folder }
            .map { (p, l) -> FolderGroup(p, l.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.path.lowercase() }
        byKey = list.associateBy { it.key }
        refreshPlayer()
    }

    fun search(query: String): List<Song> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return songs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
    }

    fun recentSongs(): List<Song> = recents.mapNotNull { byKey[it] }

    fun songsOf(d: Detail): List<Song> = when (d) {
        is Detail.OfAlbum -> albums.firstOrNull { it.id == d.id }?.songs.orEmpty()
        is Detail.OfFolder -> folders.firstOrNull { it.path == d.path }?.songs.orEmpty()
        is Detail.OfPlaylist ->
            if (d.id == FAV_ID) favs.mapNotNull { byKey[it] }.sortedBy { it.title.lowercase() }
            else playlists.firstOrNull { it.id == d.id }?.keys.orEmpty().mapNotNull { byKey[it] }
    }

    fun titleOf(d: Detail): String = when (d) {
        is Detail.OfAlbum -> albums.firstOrNull { it.id == d.id }?.name ?: "Álbum"
        is Detail.OfFolder -> folders.firstOrNull { it.path == d.path }?.name ?: "Carpeta"
        is Detail.OfPlaylist ->
            if (d.id == FAV_ID) "Favoritos" else playlists.firstOrNull { it.id == d.id }?.name ?: "Lista"
    }

    // ---------- Listas ----------

    fun createPlaylist(name: String, keys: List<String> = emptyList()): String {
        val id = UUID.randomUUID().toString()
        playlists = playlists + Playlist(id, name.trim().ifEmpty { "Nueva lista" }, keys.distinct())
        store.savePlaylists(playlists)
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        playlists = playlists.map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }) else it }
        store.savePlaylists(playlists)
    }

    fun deletePlaylist(id: String) {
        playlists = playlists.filter { it.id != id }
        store.savePlaylists(playlists)
    }

    fun addToPlaylist(id: String, keys: List<String>) {
        playlists = playlists.map { p ->
            if (p.id == id) p.copy(keys = (p.keys + keys).distinct()) else p
        }
        store.savePlaylists(playlists)
        toast("Añadido a la lista")
    }

    fun removeFromPlaylist(id: String, key: String) {
        playlists = playlists.map { p -> if (p.id == id) p.copy(keys = p.keys.filter { it != key }) else p }
        store.savePlaylists(playlists)
    }

    fun isFav(key: String): Boolean = favs.contains(key)

    fun toggleFav(key: String) {
        favs = if (favs.contains(key)) favs - key else favs + key
        store.saveFavs(favs)
    }

    private fun pushRecent(key: String) {
        recents = (listOf(key) + recents.filter { it != key }).take(60)
        store.saveRecents(recents)
    }

    // ---------- Reproducción ----------

    private fun toItem(s: Song): MediaItem = MediaItem.Builder()
        .setMediaId(s.key)
        .setUri(s.uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(s.uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(s.title)
                .setArtist(s.artist)
                .setAlbumTitle(s.album)
                .setArtworkUri(s.uri)
                .build()
        )
        .build()

    fun playQueue(list: List<Song>, startIndex: Int, shuffled: Boolean = false) {
        val c = controller ?: return
        if (list.isEmpty()) return
        c.setMediaItems(list.map { toItem(it) }, startIndex.coerceIn(0, list.lastIndex), 0L)
        c.shuffleModeEnabled = shuffled
        c.prepare()
        c.play()
    }

    fun playShuffled(list: List<Song>) {
        if (list.isEmpty()) return
        playQueue(list, (0..list.lastIndex).random(), true)
    }

    fun playNext(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playQueue(listOf(song), 0)
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, toItem(song))
            toast("Sonará a continuación")
        }
    }

    fun addToQueue(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playQueue(listOf(song), 0)
        } else {
            c.addMediaItem(toItem(song))
            toast("Añadida a la cola")
        }
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        c.seekToDefaultPosition(index)
        c.play()
    }

    fun removeFromQueue(index: Int) {
        controller?.removeMediaItem(index)
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.playWhenReady && c.playbackState != Player.STATE_ENDED) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE || c.playbackState == Player.STATE_ENDED) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            c.play()
        }
    }

    fun next() {
        controller?.seekToNext()
    }

    fun previous() {
        controller?.seekToPrevious()
    }

    fun seekTo(fraction: Float) {
        val c = controller ?: return
        val d = durationMs
        if (d > 0) {
            val target = (d * fraction.coerceIn(0f, 1f)).toLong()
            c.seekTo(target)
            positionMs = target
        }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setSpeed(value: Float) {
        controller?.setPlaybackSpeed(value)
    }

    private fun refreshPlayer() {
        val c = controller ?: return
        isPlaying = c.playWhenReady && c.playbackState != Player.STATE_ENDED
        shuffle = c.shuffleModeEnabled
        repeat = c.repeatMode
        speed = c.playbackParameters.speed
        queue = (0 until c.mediaItemCount).mapNotNull { byKey[c.getMediaItemAt(it).mediaId] }
        queueIndex = c.currentMediaItemIndex
        val key = c.currentMediaItem?.mediaId
        current = key?.let { byKey[it] }
        val d = c.duration
        durationMs = if (d != C.TIME_UNSET && d > 0) d else current?.durationMs ?: 0L
        positionMs = c.currentPosition
        if (key != null && key != lastRecorded && c.playWhenReady && current != null) {
            lastRecorded = key
            pushRecent(key)
        }
    }

    // ---------- Ecualizador y temporizador ----------

    private fun send(action: String, args: Bundle = Bundle.EMPTY, onResult: (Bundle) -> Unit = {}) {
        val c = controller ?: return
        val f = c.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        f.addListener({
            try {
                onResult(f.get().extras)
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(appCtx))
    }

    fun refreshState() = send(CMD_STATE) { applyState(it) }

    private fun applyState(b: Bundle) {
        sleepEnd = b.getLong("sleepEnd", 0L)
        eq = if (b.getBoolean("available")) {
            EqState(
                min = b.getInt("min"),
                max = b.getInt("max"),
                freqs = b.getIntArray("freqs")?.toList().orEmpty(),
                levels = b.getIntArray("levels")?.toList().orEmpty(),
                enabled = b.getBoolean("enabled")
            )
        } else null
    }

    fun setEq(levels: List<Int>, enabled: Boolean) {
        eq = eq?.copy(levels = levels, enabled = enabled)
        send(CMD_EQ_SET, Bundle().apply {
            putIntArray("levels", levels.toIntArray())
            putBoolean("enabled", enabled)
        })
    }

    fun setEqBand(band: Int, level: Int) {
        val e = eq ?: return
        if (band !in e.levels.indices) return
        setEq(e.levels.toMutableList().also { it[band] = level.coerceIn(e.min, e.max) }, true)
    }

    fun setSleepTimer(minutes: Int) {
        send(CMD_SLEEP, Bundle().apply { putInt("minutes", minutes) }) { applyState(it) }
        toast(if (minutes > 0) "Se detendrá en $minutes min" else "Temporizador desactivado")
    }

    private fun toast(msg: String) {
        Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show()
    }
}
