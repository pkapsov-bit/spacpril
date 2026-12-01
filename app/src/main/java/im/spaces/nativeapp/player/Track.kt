package im.spaces.nativeapp.player

import org.json.JSONObject

data class Track(
    val id: String,
    val src: String,
    val title: String,
    val artist: String = "",
    val cover: String = "",
    val duration: Int = 0,
) {
    val label get() = if (artist.isBlank()) title else "$artist — $title"

    fun toJson(): JSONObject = JSONObject().put("id", id).put("src", src).put("title", title)
        .put("artist", artist).put("cover", cover).put("duration", duration)

    companion object {
        fun fromJson(o: JSONObject) = Track(
            o.getString("id"), o.getString("src"), o.optString("title", "Без названия"),
            o.optString("artist"), o.optString("cover"), o.optInt("duration"),
        )
    }
}
