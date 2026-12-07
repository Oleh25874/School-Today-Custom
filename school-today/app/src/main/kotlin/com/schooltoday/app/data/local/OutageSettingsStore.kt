package com.schooltoday.app.data.local

import android.content.Context
import com.schooltoday.app.model.OutageEvent
import com.schooltoday.app.model.OutageLocationConfig
import com.schooltoday.app.model.OutageLocationType
import com.schooltoday.app.model.OutageProvider
import com.schooltoday.app.model.OutageQueue
import com.schooltoday.app.model.OutageSlotState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Локальне сховище налаштувань «Дім» / «Школа» та офлайн-кешу графіків відключень.
 * Повністю ізольоване від сесії та кешу School Today.
 */
class OutageSettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("outage_settings", Context.MODE_PRIVATE)
    private val catalogFile = File(context.filesDir, "outage_catalog_cache.json")
    private val eventsFile = File(context.filesDir, "outage_events_cache.json")

    data class CachedCatalog(
        val providers: List<OutageProvider>,
        val queues: List<OutageQueue>,
        val savedAtMs: Long,
    )

    data class CachedEvents(
        val events: List<OutageEvent>,
        val todayProviders: Set<String>,
        val tomorrowProviders: Set<String>,
        val savedAtMs: Long,
    )

    fun getLocationConfig(type: OutageLocationType): OutageLocationConfig {
        val prefix = keyPrefix(type)
        return OutageLocationConfig(
            type = type,
            providerGuid = prefs.getString("${prefix}_provider_guid", null),
            providerName = prefs.getString("${prefix}_provider_name", null),
            queueGuid = prefs.getString("${prefix}_queue_guid", null),
            queueNumber = prefs.getString("${prefix}_queue_number", null),
        )
    }

    fun saveLocationConfig(config: OutageLocationConfig) {
        val prefix = keyPrefix(config.type)
        prefs.edit()
            .putString("${prefix}_provider_guid", config.providerGuid)
            .putString("${prefix}_provider_name", config.providerName)
            .putString("${prefix}_queue_guid", config.queueGuid)
            .putString("${prefix}_queue_number", config.queueNumber)
            .apply()
    }

    suspend fun loadCatalog(): CachedCatalog? = withContext(Dispatchers.IO) {
        if (!catalogFile.exists()) return@withContext null
        runCatching {
            val root = JSONObject(catalogFile.readText(Charsets.UTF_8))
            val providersArr = root.optJSONArray("providers") ?: JSONArray()
            val queuesArr = root.optJSONArray("queues") ?: JSONArray()
            val providers = ArrayList<OutageProvider>(providersArr.length())
            for (i in 0 until providersArr.length()) {
                val o = providersArr.optJSONObject(i) ?: continue
                providers.add(
                    OutageProvider(
                        guid = o.optString("guid"),
                        name = o.optString("name"),
                        shortName = o.optString("shortName"),
                        cityName = o.optString("cityName"),
                    ),
                )
            }
            val queues = ArrayList<OutageQueue>(queuesArr.length())
            for (i in 0 until queuesArr.length()) {
                val o = queuesArr.optJSONObject(i) ?: continue
                queues.add(
                    OutageQueue(
                        guid = o.optString("guid"),
                        number = o.optString("number"),
                        providerGuid = o.optString("providerGuid"),
                    ),
                )
            }
            CachedCatalog(
                providers = providers,
                queues = queues,
                savedAtMs = root.optLong("savedAtMs", 0L),
            )
        }.getOrNull()
    }

    suspend fun saveCatalog(providers: List<OutageProvider>, queues: List<OutageQueue>) =
        withContext(Dispatchers.IO) {
            val root = JSONObject().apply {
                put("savedAtMs", System.currentTimeMillis())
                put(
                    "providers",
                    JSONArray().apply {
                        providers.forEach { p ->
                            put(
                                JSONObject().apply {
                                    put("guid", p.guid)
                                    put("name", p.name)
                                    put("shortName", p.shortName)
                                    put("cityName", p.cityName)
                                },
                            )
                        }
                    },
                )
                put(
                    "queues",
                    JSONArray().apply {
                        queues.forEach { q ->
                            put(
                                JSONObject().apply {
                                    put("guid", q.guid)
                                    put("number", q.number)
                                    put("providerGuid", q.providerGuid)
                                },
                            )
                        }
                    },
                )
            }
            writeAtomic(catalogFile, root.toString())
        }

    suspend fun loadEvents(): CachedEvents? = withContext(Dispatchers.IO) {
        if (!eventsFile.exists()) return@withContext null
        runCatching {
            val root = JSONObject(eventsFile.readText(Charsets.UTF_8))
            val eventsArr = root.optJSONArray("events") ?: JSONArray()
            val events = ArrayList<OutageEvent>(eventsArr.length())
            for (i in 0 until eventsArr.length()) {
                val o = eventsArr.optJSONObject(i) ?: continue
                val state = runCatching {
                    OutageSlotState.valueOf(o.optString("state", "UNKNOWN"))
                }.getOrDefault(OutageSlotState.UNKNOWN)
                events.add(
                    OutageEvent(
                        id = o.optString("id"),
                        date = o.optString("date"),
                        startTime = o.optString("startTime"),
                        endTime = o.optString("endTime"),
                        state = state,
                        queueGuid = o.optString("queueGuid"),
                    ),
                )
            }
            CachedEvents(
                events = events,
                todayProviders = root.optJSONArray("todayProviders").toSet(),
                tomorrowProviders = root.optJSONArray("tomorrowProviders").toSet(),
                savedAtMs = root.optLong("savedAtMs", 0L),
            )
        }.getOrNull()
    }

    suspend fun saveEvents(
        events: List<OutageEvent>,
        todayProviders: Set<String>,
        tomorrowProviders: Set<String>,
    ) = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("savedAtMs", System.currentTimeMillis())
            put("todayProviders", JSONArray(todayProviders.toList()))
            put("tomorrowProviders", JSONArray(tomorrowProviders.toList()))
            put(
                "events",
                JSONArray().apply {
                    events.forEach { e ->
                        put(
                            JSONObject().apply {
                                put("id", e.id)
                                put("date", e.date)
                                put("startTime", e.startTime)
                                put("endTime", e.endTime)
                                put("state", e.state.name)
                                put("queueGuid", e.queueGuid)
                            },
                        )
                    }
                },
            )
        }
        writeAtomic(eventsFile, root.toString())
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun JSONArray?.toSet(): Set<String> {
        if (this == null) return emptySet()
        val res = HashSet<String>(length())
        for (i in 0 until length()) {
            val v = optString(i)
            if (v.isNotEmpty()) res.add(v)
        }
        return res
    }

    private fun keyPrefix(type: OutageLocationType): String = when (type) {
        OutageLocationType.HOME -> "home"
        OutageLocationType.SCHOOL -> "school"
    }
}
