package app.tocata

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Guarda listas de reproducción, favoritos, recientes y ajustes en el teléfono. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("tocata", Context.MODE_PRIVATE)

    var includeVideo: Boolean
        get() = sp.getBoolean("video", true)
        set(value) {
            sp.edit().putBoolean("video", value).apply()
        }

    var palette: Int
        get() = sp.getInt("palette", 0)
        set(value) {
            sp.edit().putInt("palette", value).apply()
        }

    /** 0 = automático (sigue al sistema), 1 = claro, 2 = oscuro. */
    var themeMode: Int
        get() = sp.getInt("theme_mode", 0)
        set(value) {
            sp.edit().putInt("theme_mode", value).apply()
        }

    fun loadPlaylists(): List<Playlist> = try {
        val arr = JSONArray(sp.getString("playlists", "[]"))
        (0 until arr.length()).map { n ->
            val o = arr.getJSONObject(n)
            val k = o.getJSONArray("keys")
            Playlist(o.getString("id"), o.getString("name"), (0 until k.length()).map { i -> k.getString(i) })
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("keys", JSONArray(p.keys)))
        }
        sp.edit().putString("playlists", arr.toString()).apply()
    }

    fun loadRecents(): List<String> = splitLines(sp.getString("recents", ""))

    fun saveRecents(list: List<String>) {
        sp.edit().putString("recents", list.joinToString("\n")).apply()
    }

    fun loadFavs(): Set<String> = splitLines(sp.getString("favs", "")).toSet()

    fun saveFavs(set: Set<String>) {
        sp.edit().putString("favs", set.joinToString("\n")).apply()
    }

    private fun splitLines(s: String?): List<String> =
        (s ?: "").split("\n").filter { it.isNotBlank() }
}
