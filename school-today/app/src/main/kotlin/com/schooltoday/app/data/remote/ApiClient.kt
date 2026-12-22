package com.schooltoday.app.data.remote

import android.util.Log
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.local.CookieStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * HTTP-клієнт на базі спільного [OkHttpClient] (HTTP/2, пул з'єднань, gzip).
 *
 * Сесія тримається на cookie `.AspNetCore.Identity.Application`, яку сервер
 * ставить під час входу. [CookieStore] зберігає пари `name=value` зашифровано
 * на диску й переживає перезапуск застосунку.
 */
class ApiClient(
    private val baseUrl: String = BASE_URL,
    private val cookies: CookieStore? = null,
    private val httpClient: OkHttpClient = HttpClients.apiClient,
) {

    /** Колбек на 401 Unauthorized — викликається для автоматичного повторного входу. */
    var onUnauthorized: (suspend () -> Unit)? = null

    suspend fun get(
        path: String,
        params: Map<String, String?> = emptyMap(),
        allowRetry: Boolean = true,
    ): String? = execute("GET", path, params, null, allowRetry = allowRetry)

    suspend fun post(
        path: String,
        body: JSONObject,
        params: Map<String, String?> = emptyMap(),
        allowRetry: Boolean = true,
    ): String? = execute("POST", path, params, body.toString(), allowRetry = allowRetry)

    /** POST, де параметри летять у query string, а тіла немає (так робить .NET-клієнт). */
    suspend fun postParams(
        path: String,
        params: Map<String, String?>,
        allowRetry: Boolean = true,
    ): String? = execute("POST", path, params, null, allowRetry = allowRetry)

    /**
     * Легаси встановлює cookie `school=<id>` ще до `SignIn`, щоб сервер знав обрану школу.
     */
    fun setSchoolId(schoolId: Int) {
        cookies?.store(listOf("school=$schoolId"))
    }

    private suspend fun execute(
        method: String,
        path: String,
        params: Map<String, String?>,
        body: String?,
        allowRetry: Boolean = true,
    ): String? = withContext(Dispatchers.IO) {
        val url = buildUrl(path, params)

        try {
            requestWithBackoff(method, url, body, canRetryTransient = method == "GET")
        } catch (error: DataException) {
            // Якщо 401 — пробуємо автоматичний повторний вхід і повторюємо запит один раз.
            if (error.error == DataError.Unauthorized && allowRetry) {
                val handler = onUnauthorized
                if (handler != null) {
                    runCatching { handler.invoke() }
                    return@withContext execute(method, path, params, body, allowRetry = false)
                }
            }
            throw error
        }
    }

    private suspend fun requestWithBackoff(
        method: String,
        url: String,
        body: String?,
        canRetryTransient: Boolean,
    ): String {
        val maxAttempts = if (canRetryTransient) MAX_TRANSIENT_ATTEMPTS else 1
        var lastError: DataException? = null
        for (attempt in 0 until maxAttempts) {
            try {
                return requestOnce(method, url, body)
            } catch (error: DataException) {
                val isTransient = error.error == DataError.Network ||
                    (error.error is DataError.Unknown && error.error.detail?.startsWith("HTTP 5") == true)
                if (!isTransient || attempt == maxAttempts - 1) throw error
                lastError = error
                delay(TRANSIENT_BACKOFF_MS * (attempt + 1))
            }
        }
        throw lastError ?: DataException(DataError.Network)
    }

    private fun requestOnce(method: String, url: String, body: String?): String {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)

        cookies?.header()?.let { header -> builder.header("Cookie", header) }

        if (method == "POST") {
            val requestBody = (body ?: "").toRequestBody(JSON_MEDIA_TYPE)
            builder.post(requestBody)
        } else {
            builder.get()
        }

        try {
            httpClient.newCall(builder.build()).execute().use { response ->
                val setCookies = response.headers("Set-Cookie")
                if (setCookies.isNotEmpty()) {
                    cookies?.store(setCookies)
                }

                val code = response.code
                val text = response.body?.string().orEmpty()
                return when {
                    code in 200..299 -> text

                    code == 401 -> throw DataException(DataError.Unauthorized)

                    else -> {
                        if (BuildConfig.DEBUG) Log.d("ApiClient", "$method $url → HTTP $code")
                        val message = runCatching { JSONObject(text) }
                            .getOrNull()
                            ?.apiMessage()
                        throw DataException(DataError.Unknown(message ?: "HTTP $code"))
                    }
                }
            }
        } catch (error: DataException) {
            throw error
        } catch (io: IOException) {
            throw DataException(DataError.Network, io)
        }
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
        const val USER_AGENT = "SchoolToday/2.8 Android"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val MAX_TRANSIENT_ATTEMPTS = 2
        private const val TRANSIENT_BACKOFF_MS = 350L
    }
}
