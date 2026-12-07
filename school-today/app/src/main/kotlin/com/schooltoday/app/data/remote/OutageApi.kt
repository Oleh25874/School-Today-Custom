package com.schooltoday.app.data.remote

import com.schooltoday.app.model.OutageEvent
import com.schooltoday.app.model.OutageProvider
import com.schooltoday.app.model.OutageQueue
import com.schooltoday.app.model.OutageSlotState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Клієнт Convex HTTP API (`perceptive-ibex-678.convex.cloud`) для отримання
 * графіків погодинних відключень. Не використовує cookies чи сесію School Today.
 */
class OutageApi {

    companion object {
        private const val QUERY_URL = "https://perceptive-ibex-678.convex.cloud/api/query"
        private const val TIMEOUT_MS = 15_000
    }

    data class UpdatesInfo(
        val todayProviders: Set<String>,
        val tomorrowProviders: Set<String>,
    )

    suspend fun getProviders(): List<OutageProvider> = withContext(Dispatchers.IO) {
        val value = postQuery("providers:get", JSONObject())
        val arr = value as? JSONArray ?: return@withContext emptyList()
        val result = ArrayList<OutageProvider>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optBoolean("disabled", false) || obj.optBoolean("blocked", false)) continue
            val guid = obj.optString("guid").trim()
            val name = obj.optString("name").trim()
            if (guid.isEmpty() || name.isEmpty()) continue
            result.add(
                OutageProvider(
                    guid = guid,
                    name = name,
                    shortName = obj.optString("shortName").trim().ifEmpty { name },
                    cityName = obj.optString("cityName").trim(),
                ),
            )
        }
        result.sortedWith(compareBy({ it.cityName }, { it.name }))
    }

    suspend fun getQueues(): List<OutageQueue> = withContext(Dispatchers.IO) {
        val value = postQuery("queues:getAll", JSONObject())
        val arr = value as? JSONArray ?: return@withContext emptyList()
        val result = ArrayList<OutageQueue>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optBoolean("disabled", false)) continue
            val guid = obj.optString("guid").trim()
            val number = obj.optString("number").trim()
            val provider = obj.optString("provider").trim()
            if (guid.isEmpty() || provider.isEmpty()) continue
            result.add(
                OutageQueue(
                    guid = guid,
                    number = number.ifEmpty { guid },
                    providerGuid = provider,
                ),
            )
        }
        result.sortedWith(compareBy({ it.providerGuid }, { queueSortKey(it.number) }, { it.number }))
    }

    suspend fun getUpdates(): UpdatesInfo = withContext(Dispatchers.IO) {
        val value = postQuery("updates:getUpdates", JSONObject())
        val obj = value as? JSONObject ?: return@withContext UpdatesInfo(emptySet(), emptySet())
        UpdatesInfo(
            todayProviders = obj.optJSONArray("today").toStringSet(),
            tomorrowProviders = obj.optJSONArray("tomorrow").toStringSet(),
        )
    }

    suspend fun getEvents(queueGuids: List<String>, dayStartMs: Long): List<OutageEvent> =
        withContext(Dispatchers.IO) {
            if (queueGuids.isEmpty()) return@withContext emptyList()
            val args = JSONObject().apply {
                put("queues", JSONArray(queueGuids))
                put("dayStart", dayStartMs)
            }
            val value = postQuery("events:getNew", args)
            val arr = value as? JSONArray ?: return@withContext emptyList()
            val result = ArrayList<OutageEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val date = obj.optString("date").trim()
                val start = obj.optString("startTime").trim()
                val end = obj.optString("endTime").trim()
                val queueId = obj.optString("queueId").trim()
                    .ifEmpty { obj.optJSONObject("queue")?.optString("guid")?.trim().orEmpty() }
                if (date.isEmpty() || start.isEmpty() || end.isEmpty() || queueId.isEmpty()) continue
                val state = when (obj.optString("electricity").trim().lowercase()) {
                    "off" -> OutageSlotState.OFF
                    "maybe", "possible" -> OutageSlotState.MAYBE
                    "on" -> OutageSlotState.ON
                    else -> OutageSlotState.UNKNOWN
                }
                result.add(
                    OutageEvent(
                        id = obj.optString("_id").ifEmpty { "$queueId-$date-$start-$end" },
                        date = date,
                        startTime = start,
                        endTime = end,
                        state = state,
                        queueGuid = queueId,
                    ),
                )
            }
            result.sortedWith(compareBy({ it.date }, { it.startTime }, { it.endTime }))
        }

    private fun postQuery(path: String, args: JSONObject): Any? {
        val payload = JSONObject().apply {
            put("path", path)
            put("args", args)
            put("format", "json")
        }.toString()

        val conn = (URL(QUERY_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }

        try {
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("HTTP $code: $body")
            }
            val json = JSONObject(body)
            val status = json.optString("status")
            if (status != "success") {
                throw IOException(json.optString("errorMessage").ifEmpty { "Convex query error: $path" })
            }
            return json.opt("value")
        } finally {
            conn.disconnect()
        }
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        val set = HashSet<String>(length())
        for (i in 0 until length()) {
            val s = optString(i).trim()
            if (s.isNotEmpty()) set.add(s)
        }
        return set
    }

    private fun queueSortKey(number: String): Double {
        return number.replace(",", ".").toDoubleOrNull() ?: Double.MAX_VALUE
    }
}
