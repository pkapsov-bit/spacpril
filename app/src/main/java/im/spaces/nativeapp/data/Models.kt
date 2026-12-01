package im.spaces.nativeapp.data

/** Универсальная строка списка (лента, журнал, форум, сообщества, файлы, поиск…). */
data class ListItem(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val avatar: String? = null,
    val meta: String = "",
    val link: String? = null,
    val unread: Int = 0,
)

data class Contact(
    val id: Long,
    val name: String,
    val avatar: String?,
    val lastText: String,
    val lastTime: Long,
    val newCount: Int,
    val isTalk: Boolean,
    val online: Boolean,
)

data class Message(
    val id: Long,
    val author: String,
    val avatar: String?,
    val text: String,
    val date: String,
    val incoming: Boolean,
    val unread: Boolean,
)

data class MyProfile(val nid: Long, val name: String, val avatar: String?, val ck: String)
