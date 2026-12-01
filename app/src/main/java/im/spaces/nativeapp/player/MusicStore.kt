package im.spaces.nativeapp.player

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Избранное и плейлисты пользователя. Хранится в SharedPreferences. */
object MusicStore {
    class Playlist(val id: String, val name: String, val tracks: SnapshotStateList<Track>)

    val favs = mutableStateListOf<Track>()
    val playlists = mutableStateListOf<Playlist>()
    private lateinit var prefs: SharedPreferences

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("music", Context.MODE_PRIVATE)
        try {
            JSONArray(prefs.getString("favs", "[]")).let { a ->
                for (i in 0 until a.length()) favs.add(Track.fromJson(a.getJSONObject(i)))
            }
            JSONArray(prefs.getString("pls", "[]")).let { a ->
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    val ts = o.getJSONArray("tracks")
                    val list = mutableStateListOf<Track>()
                    for (j in 0 until ts.length()) list.add(Track.fromJson(ts.getJSONObject(j)))
                    playlists.add(Playlist(o.getString("id"), o.getString("name"), list))
                }
            }
        } catch (_: Exception) { }
    }

    private fun save() {
        val f = JSONArray().also { a -> favs.forEach { a.put(it.toJson()) } }
        val p = JSONArray().also { a ->
            playlists.forEach { pl ->
                a.put(JSONObject().put("id", pl.id).put("name", pl.name)
                    .put("tracks", JSONArray().also { ta -> pl.tracks.forEach { ta.put(it.toJson()) } }))
            }
        }
        prefs.edit().putString("favs", f.toString()).putString("pls", p.toString()).apply()
    }

    fun isFav(id: String) = favs.any { it.id == id }

    fun toggleFav(t: Track) {
        val i = favs.indexOfFirst { it.id == t.id }
        if (i >= 0) favs.removeAt(i) else favs.add(0, t)
        save()
    }

    fun createPlaylist(name: String): Playlist {
        val p = Playlist(UUID.randomUUID().toString(), name.trim().ifBlank { "Плейлист" }, mutableStateListOf())
        playlists.add(p); save(); return p
    }

    fun deletePlaylist(p: Playlist) { playlists.remove(p); save() }

    fun addToPlaylist(p: Playlist, t: Track) {
        if (p.tracks.none { it.id == t.id }) { p.tracks.add(t); save() }
    }

    fun removeFromPlaylist(p: Playlist, t: Track) { p.tracks.removeAll { it.id == t.id }; save() }
}
