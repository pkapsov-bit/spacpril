package im.spaces.nativeapp.data

import im.spaces.nativeapp.core.*
import org.json.JSONObject

private fun JSONObject.avatarUrl(vararg keys: String): String? {
    for (k in keys) {
        val v = optString(k, "")
        if (v.isNotBlank() && v != "null") return if (v.startsWith("http")) v else "${SpacesApi.baseUrl.trimEnd('/')}/${v.trimStart('/')}"
    }
    return null
}

/** Вход / выход / проверка сессии. Метод login: login, password (+ tm, Unfreeze, Call_reg, rid). */
object SessionRepo {
    @Volatile var me: MyProfile? = null

    suspend fun login(login: String, password: String, captchaCode: String? = null): ApiResult {
        val r = SpacesApi.call("session", "login",
            mapOf("login" to login, "password" to password, "captcha_code" to captchaCode))
        if (r.ok) me = parseMe(r.json)
        return r
    }

    /** true, если сохранённая cookie-сессия ещё действует. */
    suspend fun check(): Boolean = try {
        val r = SpacesApi.call("session", "check")
        if (r.ok) { me = parseMe(r.json) ?: me; me != null || r.json.has("CK") } else false
    } catch (e: Exception) { false }

    suspend fun logout() {
        try { SpacesApi.call("session", "logout", mapOf("Ck" to (me?.ck ?: ""))) } catch (_: Exception) {}
        SpacesApi.clearSession(); me = null
    }

    private fun parseMe(j: JSONObject): MyProfile? {
        val u = j.optJSONObject("user") ?: j.optJSONObject("session") ?: j
        val ck = u.optString("CK").ifBlank { j.optString("CK") }
        val nid = u.optLong("nid", 0)
        val name = u.optString("name")
        if (name.isBlank() && nid == 0L) return null
        return MyProfile(nid, name, u.avatarUrl("avatar"), ck)
    }
}

/** Почта и личные диалоги (api/mail). Поля ответа взяты из ContactModel / MessageModel оригинала. */
object MailRepo {
    suspend fun contacts(offset: Int = 0, limit: Int = 30, list: Int = 0): List<Contact> {
        val j = SpacesApi.callOk("mail", "getContacts", mapOf("List" to list, "O" to offset, "L" to limit))
        return j.listOf("contacts", "list", "items").mapObjects { c ->
            Contact(
                id = c.optLong("id", c.optLong("code")),
                name = c.str("name").ifBlank { c.str("talk_name") },
                avatar = c.avatarUrl("avatar", "author_avatar"),
                lastText = c.str("message").ifBlank { c.str("last_message_widget") }.stripMarkup(),
                lastTime = c.optLong("last_time", c.optLong("mtime")),
                newCount = c.optInt("new_cnt"),
                isTalk = c.optInt("talk_id") > 0,
                online = c.optInt("online_status") > 0,
            )
        }
    }

    suspend fun messages(contactId: Long, offset: Int = 0, limit: Int = 30, list: Int = 0): List<Message> {
        val j = SpacesApi.callOk("mail", "getMessages",
            mapOf("Contact" to contactId, "List" to list, "L" to limit, "O" to offset, "Inv" to 1))
        val myName = SessionRepo.me?.name
        return j.listOf("messages", "list", "items").mapObjects { m ->
            val author = m.str("author").ifBlank { m.str("from_name") }
            Message(
                id = m.optLong("id"),
                author = author,
                avatar = m.avatarUrl("avatar"),
                text = m.str("text").ifBlank { m.str("full_text") }.stripMarkup(),
                date = m.str("date"),
                incoming = myName == null || author != myName,
                unread = m.optInt("not_read") > 0,
            )
        }
    }

    suspend fun send(contactId: Long, text: String) {
        SpacesApi.callOk("mail", "sendMessage",
            mapOf("Contact" to contactId, "texttT" to text, "android_app" to 1, "Con" to 1))
    }

    suspend fun markRead(contactId: Long) {
        SpacesApi.call("mail", "markContactsAsRead", mapOf("CoNtacts" to contactId))
    }
}

/** Универсальные «списочные» разделы. Каждый описан модулем/методом/параметрами из ApiConst + контроллеров. */
object Feeds {
    private fun map(arr: org.json.JSONArray, titleKeys: List<String>, subKeys: List<String>): List<ListItem> =
        arr.mapObjects { o ->
            fun first(keys: List<String>) = keys.firstNotNullOfOrNull { k -> o.str(k).takeIf { it.isNotBlank() } } ?: ""
            ListItem(
                id = o.str("id").ifBlank { o.str("nid") }.ifBlank { o.hashCode().toString() },
                title = first(titleKeys).stripMarkup(),
                subtitle = first(subKeys).stripMarkup(),
                avatar = o.avatarUrl("avatar", "author_avatar", "previewURL"),
                meta = o.str("date").ifBlank { o.str("time") },
                link = o.str("link").ifBlank { o.str("url") }.ifBlank { o.str("readUrl") }.ifBlank { null },
                unread = o.optInt("new"),
            )
        }

    suspend fun lenta(offset: Int = 0, limit: Int = 20): List<ListItem> =
        map(SpacesApi.callOk("lenta", "getObjects", mapOf("O" to offset, "L" to limit)).listOf("objects", "items", "list"),
            listOf("author_name", "real_author_name", "name", "text"), listOf("text", "object", "event_type"))

    suspend fun journal(offset: Int = 0, limit: Int = 20): List<ListItem> =
        map(SpacesApi.callOk("journal", "getRecords", mapOf("O" to offset, "L" to limit)).listOf("records", "items", "list"),
            listOf("user_name", "comm_name", "name"), listOf("message", "text"))

    suspend fun friends(offset: Int = 0, limit: Int = 30, query: String? = null): List<ListItem> =
        map(SpacesApi.callOk("friends", "list", mapOf("O" to offset, "L" to limit, "query" to query)).listOf("users", "list", "items"),
            listOf("name", "real_name"), listOf("city", "last_time"))

    suspend fun friendRequests(offset: Int = 0, limit: Int = 30): List<ListItem> =
        map(SpacesApi.callOk("friends", "pendings", mapOf("O" to offset, "L" to limit)).listOf("users", "list", "items"),
            listOf("name", "real_name"), listOf("city", "message"))

    suspend fun diary(offset: Int = 0, limit: Int = 20): List<ListItem> =
        map(SpacesApi.callOk("diary", "getTopics", mapOf("P" to (offset / limit + 1))).listOf("topics", "items", "list"),
            listOf("subject", "header"), listOf("header", "channel_name"))

    suspend fun search(query: String): List<ListItem> =
        map(SpacesApi.callOk("search", "getSuggestions", mapOf("q" to query, "word" to query)).listOf("items", "list", "users"),
            listOf("name", "title", "text"), listOf("type", "info"))

    suspend fun comments(type: Int, objectId: Long, page: Int = 1): List<ListItem> =
        map(SpacesApi.callOk("comments", "getContainer", mapOf("Type" to type, "Id" to objectId, "P" to page)).listOf("comments", "items", "list"),
            listOf("user"), listOf("text"))
}
