package com.schooltoday.app.data.repository

import com.schooltoday.app.data.local.OutageSettingsStore
import com.schooltoday.app.data.remote.OutageApi
import com.schooltoday.app.model.OutageEvent
import com.schooltoday.app.model.OutageLocationConfig
import com.schooltoday.app.model.OutageLocationType
import com.schooltoday.app.model.OutageProvider
import com.schooltoday.app.model.OutageQueue
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.ZoneId

/**
 * Репозиторій відключень світла для «Дому» та «Школи» з дисковим кешем.
 */
class OutageRepository(
    private val api: OutageApi,
    private val store: OutageSettingsStore,
) {

    companion object {
        val KYIV_ZONE: ZoneId = ZoneId.of("Europe/Kyiv")
        private const val CATALOG_TTL_MS = 6 * 60 * 60 * 1000L // 6 годин
    }

    data class CatalogData(
        val providers: List<OutageProvider>,
        val queues: List<OutageQueue>,
    )

    data class SchedulesData(
        val events: List<OutageEvent>,
        val todayProviders: Set<String>,
        val tomorrowProviders: Set<String>,
        val savedAtMs: Long,
        val isFromCache: Boolean,
    )

    private val _homeConfig = MutableStateFlow(store.getLocationConfig(OutageLocationType.HOME))
    val homeConfig: StateFlow<OutageLocationConfig> = _homeConfig.asStateFlow()

    private val _schoolConfig = MutableStateFlow(store.getLocationConfig(OutageLocationType.SCHOOL))
    val schoolConfig: StateFlow<OutageLocationConfig> = _schoolConfig.asStateFlow()

    fun saveLocation(
        type: OutageLocationType,
        provider: OutageProvider,
        queue: OutageQueue,
    ) {
        val updated = OutageLocationConfig(
            type = type,
            providerGuid = provider.guid,
            providerName = provider.shortName.ifBlank { provider.name },
            queueGuid = queue.guid,
            queueNumber = queue.number,
        )
        store.saveLocationConfig(updated)
        when (type) {
            OutageLocationType.HOME -> _homeConfig.value = updated
            OutageLocationType.SCHOOL -> _schoolConfig.value = updated
        }
    }

    suspend fun getCatalog(forceRefresh: Boolean = false): Result<CatalogData> {
        val cached = store.loadCatalog()
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && cached.providers.isNotEmpty() &&
            now - cached.savedAtMs < CATALOG_TTL_MS
        ) {
            return Result.success(CatalogData(cached.providers, cached.queues))
        }
        return runCatching {
            coroutineScope {
                val providersDef = async { api.getProviders() }
                val queuesDef = async { api.getQueues() }
                val providers = providersDef.await()
                val queues = queuesDef.await()
                store.saveCatalog(providers, queues)
                CatalogData(providers, queues)
            }
        }.recoverCatching { error ->
            if (cached != null && cached.providers.isNotEmpty()) {
                CatalogData(cached.providers, cached.queues)
            } else {
                throw error
            }
        }
    }

    suspend fun getSchedules(): Result<SchedulesData> {
        val queueGuids = listOfNotNull(
            _homeConfig.value.queueGuid?.takeIf { it.isNotBlank() },
            _schoolConfig.value.queueGuid?.takeIf { it.isNotBlank() },
        ).distinct()

        if (queueGuids.isEmpty()) {
            return Result.success(
                SchedulesData(
                    events = emptyList(),
                    todayProviders = emptySet(),
                    tomorrowProviders = emptySet(),
                    savedAtMs = System.currentTimeMillis(),
                    isFromCache = false,
                ),
            )
        }

        val dayStartMs = LocalDate.now(KYIV_ZONE)
            .atStartOfDay(KYIV_ZONE)
            .toInstant()
            .toEpochMilli()

        return runCatching {
            coroutineScope {
                val updatesDef = async { api.getUpdates() }
                val eventsDef = async { api.getEvents(queueGuids, dayStartMs) }
                val updates = updatesDef.await()
                val events = eventsDef.await()
                store.saveEvents(events, updates.todayProviders, updates.tomorrowProviders)
                SchedulesData(
                    events = events,
                    todayProviders = updates.todayProviders,
                    tomorrowProviders = updates.tomorrowProviders,
                    savedAtMs = System.currentTimeMillis(),
                    isFromCache = false,
                )
            }
        }.recoverCatching { error ->
            val cached = store.loadEvents()
            if (cached != null) {
                SchedulesData(
                    events = cached.events,
                    todayProviders = cached.todayProviders,
                    tomorrowProviders = cached.tomorrowProviders,
                    savedAtMs = cached.savedAtMs,
                    isFromCache = true,
                )
            } else {
                throw error
            }
        }
    }

    suspend fun getCachedSchedules(): SchedulesData? {
        val cached = store.loadEvents() ?: return null
        return SchedulesData(
            events = cached.events,
            todayProviders = cached.todayProviders,
            tomorrowProviders = cached.tomorrowProviders,
            savedAtMs = cached.savedAtMs,
            isFromCache = true,
        )
    }

    /** Фоновий прогрів каталогу й графіків відключень, щоб екран працював офлайн. */
    suspend fun preloadCache() {
        runCatching { getCatalog(forceRefresh = false) }
        val hasConfiguredLocation =
            !_homeConfig.value.queueGuid.isNullOrBlank() ||
                !_schoolConfig.value.queueGuid.isNullOrBlank()
        if (hasConfiguredLocation) {
            runCatching { getSchedules() }
        }
    }
}
