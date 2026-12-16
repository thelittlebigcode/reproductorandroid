package app.tocata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size

/** Carga las carátulas: miniatura del sistema (Android 10+) o imagen incrustada en el archivo. */
object ArtLoader {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val missing = HashSet<String>()

    private fun keyFor(song: Song, px: Int): String =
        if (!song.isVideo && song.albumId > 0) "al:${song.albumId}@$px" else "${song.key}@$px"

    fun cached(song: Song?, px: Int): Bitmap? = song?.let { cache.get(keyFor(it, px)) }

    fun load(ctx: Context, song: Song, px: Int): Bitmap? {
        val k = keyFor(song, px)
        cache.get(k)?.let { return it }
        synchronized(missing) { if (missing.contains(k)) return null }
        val bmp = loadUri(ctx, song.uri, px)
        if (bmp != null) cache.put(k, bmp) else synchronized(missing) { missing.add(k) }
        return bmp
    }

    fun loadUri(ctx: Context, uri: Uri, px: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                return ctx.contentResolver.loadThumbnail(uri, Size(px, px), null)
            } catch (_: Exception) {
            }
        }
        return embedded(ctx, uri, px)
    }

    private fun embedded(ctx: Context, uri: Uri, px: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(ctx, uri)
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= px && bounds.outHeight / (sample * 2) >= px) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
