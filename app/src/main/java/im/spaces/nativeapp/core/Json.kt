package im.spaces.nativeapp.core

import org.json.JSONArray
import org.json.JSONObject

inline fun <T> JSONArray.mapObjects(f: (JSONObject) -> T): List<T> =
    (0 until length()).mapNotNull { optJSONObject(it)?.let(f) }

/**
 * Серверные списки приходят под разными ключами. Берём первый найденный массив из [keys],
 * иначе первый попавшийся массив. ⚠️ Ключи надо сверить с реальными ответами сервера.
 */
fun JSONObject.listOf(vararg keys: String): JSONArray {
    for (k in keys) optJSONArray(k)?.let { return it }
    val it = keys()
    while (it.hasNext()) optJSONArray(it.next())?.let { a -> return a }
    return JSONArray()
}

fun JSONObject.str(key: String, def: String = ""): String =
    if (isNull(key)) def else optString(key, def)

/** Убирает HTML-теги из текстов, которые сервер присылает с разметкой. */
fun String.stripMarkup(): String =
    replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").trim()
