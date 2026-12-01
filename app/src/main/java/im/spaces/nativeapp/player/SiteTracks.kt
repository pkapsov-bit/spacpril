package im.spaces.nativeapp.player

import im.spaces.nativeapp.core.SpacesApi
import org.jsoup.Jsoup
import java.net.URLDecoder

/**
 * Достаёт треки со страницы сайта. Разметка та же, что читал плеер в браузере:
 * элементы .player_item с data-src / data-nid / data-title / data-artist / data-cover / data-duration-value.
 * Если их нет — ищет прямые ссылки на аудиофайлы. ⚠️ Проверено только по коду плеера, не на живом сайте.
 */
object SiteTracks {
    private val AUDIO_EXT = Regex("""\.(mp3|m4a|aac|ogg|oga|opus|wav|flac)(\?|#|$)""", RegexOption.IGNORE_CASE)

    fun resolve(input: String): String {
        val s = input.trim()
        return if (s.startsWith("http://") || s.startsWith("https://")) s else SpacesApi.baseUrl + s.trimStart('/')
    }

    suspend fun load(input: String): List<Track> {
        val url = resolve(input)
        return parse(SpacesApi.fetchHtml(url), url)
    }

    private fun nameOf(url: String): String = try {
        val last = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        URLDecoder.decode(last, "UTF-8").replace(AUDIO_EXT, "").ifBlank { "Без названия" }
    } catch (e: Exception) { "Без названия" }

    fun parse(html: String, base: String): List<Track> {
        val doc = Jsoup.parse(html, base)
        val map = LinkedHashMap<String, Track>()
        for (n in doc.select(".player_item[data-src]")) {
            val src = n.absUrl("data-src")
            if (src.isBlank()) continue
            val id = n.attr("data-nid").ifBlank { src }
            if (id in map) continue
            map[id] = Track(
                id = id, src = src,
                title = n.attr("data-title").trim().ifBlank { "Без названия" },
                artist = n.attr("data-artist").trim(),
                cover = n.absUrl("data-cover"),
                duration = n.attr("data-duration-value").toDoubleOrNull()?.toInt() ?: 0,
            )
        }
        if (map.isNotEmpty()) return map.values.toList()
        for (n in doc.select("audio[src], audio source[src], a[href]")) {
            val attr = if (n.hasAttr("src")) "src" else "href"
            if (!AUDIO_EXT.containsMatchIn(n.attr(attr))) continue
            val src = n.absUrl(attr)
            if (src.isBlank() || src in map) continue
            val title = if (n.tagName() == "a") n.text().trim() else n.closest("audio")?.attr("title").orEmpty().trim()
            map[src] = Track(src, src, title.ifBlank { nameOf(src) })
        }
        return map.values.toList()
    }
}
