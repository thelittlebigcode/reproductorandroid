package app.tocata

import android.net.Uri

data class Song(
    val key: String,
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val folder: String,
    val isVideo: Boolean,
    val addedSec: Long
)

data class Album(val id: Long, val name: String, val artist: String, val songs: List<Song>)

data class FolderGroup(val path: String, val songs: List<Song>) {
    val name: String get() = path.substringAfterLast('/').ifEmpty { path }
}

data class Playlist(val id: String, val name: String, val keys: List<String>)

sealed interface Detail {
    data class OfAlbum(val id: Long) : Detail
    data class OfFolder(val path: String) : Detail
    data class OfPlaylist(val id: String) : Detail
}

const val FAV_ID = "__fav__"

fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L)) / 1000
    val m = total / 60
    val h = m / 60
    return if (h > 0) "%d:%02d:%02d".format(h, m % 60, total % 60)
    else "%02d:%02d".format(m, total % 60)
}
