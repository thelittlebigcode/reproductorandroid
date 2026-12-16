package app.tocata

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore

/** Lee la música (y opcionalmente videos mp4) de todo el almacenamiento del teléfono mediante MediaStore. */
object MediaRepository {

    fun load(ctx: Context, includeVideo: Boolean): List<Song> {
        val out = ArrayList<Song>()
        try {
            out.addAll(queryAudio(ctx))
        } catch (_: SecurityException) {
        }
        if (includeVideo) {
            try {
                out.addAll(queryVideo(ctx))
            } catch (_: SecurityException) {
            }
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun queryAudio(ctx: Context): List<Song> {
        val collection = if (Build.VERSION.SDK_INT >= 29)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val pathCol = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH
        else MediaStore.Audio.Media.DATA

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            pathCol
        )
        val selection = "${MediaStore.Audio.Media.DURATION} >= 5000 AND " +
            "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0"

        val out = ArrayList<Song>()
        ctx.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val iPath = c.getColumnIndexOrThrow(pathCol)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val fileName = c.getString(iName) ?: ""
                val title = c.getString(iTitle)?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.')
                out.add(
                    Song(
                        key = "a:$id",
                        id = id,
                        uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                        title = title,
                        artist = clean(c.getString(iArtist), "Artista desconocido"),
                        album = clean(c.getString(iAlbum), "Álbum desconocido"),
                        albumId = c.getLong(iAlbumId),
                        durationMs = c.getLong(iDur),
                        folder = folderOf(c.getString(iPath)),
                        isVideo = false,
                        addedSec = c.getLong(iAdded)
                    )
                )
            }
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun queryVideo(ctx: Context): List<Song> {
        val collection = if (Build.VERSION.SDK_INT >= 29)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val pathCol = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH
        else MediaStore.Video.Media.DATA

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.ARTIST,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DISPLAY_NAME,
            pathCol
        )
        val selection = "${MediaStore.Video.Media.DURATION} >= 5000"

        val out = ArrayList<Song>()
        ctx.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Video.Media.ARTIST)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val iName = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val iPath = c.getColumnIndexOrThrow(pathCol)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val fileName = c.getString(iName) ?: ""
                val title = c.getString(iTitle)?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.')
                out.add(
                    Song(
                        key = "v:$id",
                        id = id,
                        uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                        title = title,
                        artist = clean(c.getString(iArtist), "Video"),
                        album = "Videos",
                        albumId = 0L,
                        durationMs = c.getLong(iDur),
                        folder = folderOf(c.getString(iPath)),
                        isVideo = true,
                        addedSec = c.getLong(iAdded)
                    )
                )
            }
        }
        return out
    }

    private fun clean(value: String?, fallback: String): String =
        if (value.isNullOrBlank() || value == "<unknown>") fallback else value

    private fun folderOf(raw: String?): String {
        var p = raw ?: return "Raíz"
        if (p.startsWith("/")) {
            p = p.substringBeforeLast('/')
            p = p.removePrefix("/storage/emulated/0")
        }
        p = p.trim('/')
        return p.ifEmpty { "Raíz" }
    }
}
