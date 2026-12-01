package im.spaces.nativeapp.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Коды ответа сервера (ApiConst.API_CODE.COMMON в оригинальном APK). */
object ApiCode {
    const val SUCCESS = 0
    const val NEED_CAPTCHA = 1
    const val UNKNOWN_METHOD = 2
    const val USER_NOT_FOUND = 3
    const val WRONG_CAPTCHA = 4
    const val WRONG_CK = 8
    const val FORBIDDEN = 11
    const val OBJECT_NOT_FOUND = 20
    const val NOT_ENOUGH_KARMA = 32
}

/** Результат API-вызова. [json] — весь ответ сервера. */
data class ApiResult(val code: Int, val json: JSONObject) {
    val ok get() = code == ApiCode.SUCCESS
    val errorText: String
        get() = json.optString("message").ifBlank { json.optString("error") }
            .ifBlank { "Ошибка сервера (код $code)" }
}

class ApiException(val code: Int, message: String) : Exception(message)

/** Cookie-хранилище: сессия живёт между запусками. */
private class PersistentCookieJar(private val prefs: SharedPreferences) : CookieJar {
    private val cache = HashMap<String, Cookie>()

    init {
        prefs.all.forEach { (k, v) ->
            if (v is String) {
                val host = k.substringBefore('|')
                val url = HttpUrl.Builder().scheme("https").host(host).build()
                Cookie.parse(url, v)?.let { cache[k] = it }
            }
        }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val ed = prefs.edit()
        for (c in cookies) {
            val key = "${c.domain}|${c.name}"
            if (c.expiresAt < System.currentTimeMillis()) { cache.remove(key); ed.remove(key) }
            else { cache[key] = c; ed.putString(key, c.toString()) }
        }
        ed.apply()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        cache.values.filter { it.matches(url) && it.expiresAt >= System.currentTimeMillis() }

    @Synchronized
    fun clear() { cache.clear(); prefs.edit().clear().apply() }

    @Synchronized
    fun all(): List<Cookie> = cache.values.filter { it.expiresAt >= System.currentTimeMillis() }
}

/**
 * Клиент API Spaces. Формат (выяснен по декомпиляции ApiQuery):
 *   POST https://<host>/api/<module>/<method>/
 *   Content-Type: application/x-www-form-urlencoded   (multipart — только для файлов)
 *   Заголовок  x-proxy: spaces,  своя строка User-Agent
 *   В теле всегда "Android=1", "method=<имя метода>" + параметры метода.
 */
object SpacesApi {
    val HOSTS = listOf("spaces-app.org", "spcs.social", "spac1.info")
    @Volatile var host: String = HOSTS.first()
    val baseUrl get() = "https://$host/"

    private lateinit var jar: PersistentCookieJar
    private lateinit var client: OkHttpClient
    lateinit var prefs: SharedPreferences
        private set
    const val USER_AGENT = "SpacesNative/0.1 (Android)"

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("spaces_native", Context.MODE_PRIVATE)
        host = prefs.getString("host", HOSTS.first()) ?: HOSTS.first()
        jar = PersistentCookieJar(ctx.getSharedPreferences("spaces_cookies", Context.MODE_PRIVATE))
        client = OkHttpClient.Builder()
            .cookieJar(jar)
            .followRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("x-proxy", "spaces").build())
            }.build()
    }

    fun changeHost(h: String) { host = h; prefs.edit().putString("host", h).apply() }
    fun clearSession() = jar.clear()

    private const val WEB_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    /** Клиент «как браузер»: та же cookie-сессия, но обычный мобильный User-Agent. Для HTML-страниц и аудиофайлов. */
    private val webClient: OkHttpClient by lazy {
        client.newBuilder().apply { interceptors().clear() }
            .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", WEB_UA).build()) }
            .build()
    }
    val webHttpClient: OkHttpClient get() = webClient

    suspend fun fetchHtml(url: String): String = withContext(Dispatchers.IO) {
        webClient.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw ApiException(r.code, "HTTP ${r.code}")
            r.body?.string().orEmpty()
        }
    }
    val httpClient get() = client

    /** Вызов метода API. Бросает [ApiException] при сетевых/форматных сбоях; код ответа — в [ApiResult]. */
    suspend fun call(module: String, method: String, params: Map<String, Any?> = emptyMap()): ApiResult =
        withContext(Dispatchers.IO) {
            val body = FormBody.Builder().add("Android", "1").add("method", method)
            params.forEach { (k, v) -> if (v != null) body.add(k, v.toString()) }
            val req = Request.Builder().url("${baseUrl}api/$module/$method/").post(body.build()).build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw ApiException(resp.code, "HTTP ${resp.code}")
                val json = try { JSONObject(text) } catch (e: Exception) {
                    throw ApiException(-1, "Сервер вернул не JSON")
                }
                ApiResult(json.optInt("code", ApiCode.SUCCESS), json)
            }
        }

    /** Как [call], но при ненулевом коде бросает [ApiException]. */
    suspend fun callOk(module: String, method: String, params: Map<String, Any?> = emptyMap()): JSONObject {
        val r = call(module, method, params)
        if (!r.ok) throw ApiException(r.code, r.errorText)
        return r.json
    }
}
