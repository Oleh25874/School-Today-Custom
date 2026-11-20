package com.schooltoday.app.data.remote

import android.util.Log
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.local.CookieStore
import com.schooltoday.app.data.local.DeviceIdProvider
import com.schooltoday.app.data.local.JsonCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

/**
 * HTTP-клієнт на `HttpURLConnection` + `org.json` — жодних сторонніх залежностей.
 *
 * Сесія тримається на cookie `.AspNetCore.Identity.Application`, яку сервер
 * ставить під час входу. `HttpURLConnection` не має cookie-jar, тому його
 * замінює [CookieJar]: він зберігає пари `name=value` на диску й переживає
 * перезапуск застосунку.
 */
class ApiClient(
    private val baseUrl: String = BASE_URL,
    private val cache: JsonCache? = null,
    private val cookies: CookieStore? = null,
) {

    /** Колбек на 401 Unauthorized — викликається для автоматичного повторного входу. */
    var onUnauthorized: (() -> Unit)? = null

    /**
     * Виконує запит і повертає тіло відповіді.
     *
     * @param ttlMs якщо > 0, свіжа відповідь береться з диска, а при мережевій
     *   помилці повертається застаріла копія — екран не стає порожнім без інтернету.
     */
    suspend fun get(
        path: String,
        params: Map<String, String?> = emptyMap(),
        ttlMs: Long = 0L,
    ): String? = execute("GET", path, params, null, ttlMs)

    suspend fun post(
        path: String,
        body: JSONObject,
        params: Map<String, String?> = emptyMap(),
        ttlMs: Long = 0L,
    ): String? = execute("POST", path, params, body.toString(), ttlMs)

    /** POST, де параметри летять у query string, а тіла немає (так робить .NET-клієнт). */
    suspend fun postParams(
        path: String,
        params: Map<String, String?>,
        ttlMs: Long = 0L,
    ): String? = execute("POST", path, params, null, ttlMs)

    /**
     * Легаси встановлює cookie `school=<id>` через `IRestServiceClient.SetSchoolID` ще до `SignIn`
     * (див. `LoadingViewModel.Initialize` / `AccountManager.authenticateUser`), щоб сервер знав
     * обрану школу. Повторюємо ту саму поведінку перед запитом входу.
     */
    fun setSchoolId(schoolId: Int) {
        cookies?.store(listOf("school=$schoolId"))
    }

    private suspend fun execute(
        method: String,
        path: String,
        params: Map<String, String?>,
        body: String?,
        ttlMs: Long,
    ): String? = withContext(Dispatchers.IO) {
        val url = buildUrl(path, params)
        val cacheKey = "$method $url $body"
        val cached = cache?.read(cacheKey)

        if (ttlMs > 0 && cached != null && cached.ageMs < ttlMs) {
            return@withContext cached.body
        }

        try {
            val fresh = request(method, url, body)
            // Кешуємо лише те, що явно попросили (GET-подібні знімки).
            // Відповіді входу містять дані акаунта і на диску не потрібні.
            if (ttlMs > 0) cache?.write(cacheKey, fresh)
            fresh
        } catch (error: DataException) {
            // Якщо 401 — пробуємо автоматичний повторний вхід і повторюємо запит один раз.
            if (error.error == DataError.Unauthorized) {
                onUnauthorized?.invoke()
                return@withContext execute(method, path, params, body, ttlMs)
            }
            // Мережа впала — віддаємо те, що вже маємо, замість порожнього екрана.
            if (cached != null && error.error == DataError.Network) cached.body else throw error
        }
    }

    private fun request(method: String, url: String, body: String?): String {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Encoding", "gzip")
                setRequestProperty("User-Agent", USER_AGENT)
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                cookies?.header()?.let { header -> setRequestProperty("Cookie", header) }
            }

            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray()) }
            }

            storeCookies(connection)

            val code = connection.responseCode
            when {
                code in 200..299 -> return readBody(connection)

                code == 401 || code == 403 || code in 300..399 ->
                    throw DataException(DataError.Unauthorized)

                else -> {
                    val text = runCatching { readBody(connection) }.getOrNull()
                    // Тіло відповіді може містити персональні дані, тому в лог
                    // пишемо лише метод, шлях і код — і тільки в debug.
                    if (BuildConfig.DEBUG) Log.d("ApiClient", "$method $url → HTTP $code")
                    val message = runCatching { JSONObject(text.orEmpty()) }
                        .getOrNull()
                        ?.apiMessage()
                    throw DataException(DataError.Unknown(message ?: "HTTP $code"))
                }
            }
        } catch (io: IOException) {
            throw DataException(DataError.Network, io)
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBody(connection: HttpURLConnection): String {
        val stream = connection.inputStream
        val readable = if (connection.contentEncoding?.contains("gzip") == true) {
            GZIPInputStream(stream)
        } else {
            stream
        }
        return readable.bufferedReader().use { it.readText() }
    }

    /** Кожен `Set-Cookie` відповіді віддаємо [CookieJar], який збереже його на диску. */
    private fun storeCookies(connection: HttpURLConnection) {
        val jar = cookies ?: return
        val headers = connection.headerFields
            .filterKeys { it?.equals("Set-Cookie", ignoreCase = true) == true }
            .values
            .flatten()
        jar.store(headers)
    }

    private fun buildUrl(path: String, params: Map<String, String?>): String {
        val query = params
            .filterValues { it != null }
            .entries
            .joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }
        val normalized = path.removePrefix("/")
        return "$baseUrl/$normalized" + if (query.isEmpty()) "" else "?$query"
    }

    companion object {
        const val BASE_URL = "https://school-today.com"

        /** Версія береться зі збірки, а не дублюється рядком у коді. */
        val USER_AGENT = "SchoolToday/${BuildConfig.VERSION_NAME} (Android)"

        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
    }
}
