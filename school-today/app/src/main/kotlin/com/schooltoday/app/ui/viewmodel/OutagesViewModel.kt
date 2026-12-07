package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.repository.OutageRepository
import com.schooltoday.app.model.DayOutageSchedule
import com.schooltoday.app.model.LocationOutageState
import com.schooltoday.app.model.OutageEvent
import com.schooltoday.app.model.OutageLocationConfig
import com.schooltoday.app.model.OutageLocationType
import com.schooltoday.app.model.OutageProvider
import com.schooltoday.app.model.OutageQueue
import com.schooltoday.app.model.OutageSlotState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Immutable
data class OutagesUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOfflineCache: Boolean = false,
    val savedAtMs: Long? = null,
    val errorMessage: String? = null,
    val selectedLocation: OutageLocationType = OutageLocationType.HOME,
    val homeState: LocationOutageState = LocationOutageState(OutageLocationConfig(OutageLocationType.HOME)),
    val schoolState: LocationOutageState = LocationOutageState(OutageLocationConfig(OutageLocationType.SCHOOL)),
    val editingLocation: OutageLocationType? = null,
    val isLoadingCatalog: Boolean = false,
    val catalogError: String? = null,
    val providers: List<OutageProvider> = emptyList(),
    val queues: List<OutageQueue> = emptyList(),
)

/**
 * ViewModel екрана відключень світла для «Дому» та «Школи».
 */
class OutagesViewModel(
    container: AppContainer,
) : ViewModel() {

    private val repo: OutageRepository = container.outageRepository

    private val _state = MutableStateFlow(
        OutagesUiState(
            homeState = LocationOutageState(repo.homeConfig.value),
            schoolState = LocationOutageState(repo.schoolConfig.value),
        ),
    )
    val state: StateFlow<OutagesUiState> = _state.asStateFlow()

    private var lastSchedules: OutageRepository.SchedulesData? = null

    init {
        viewModelScope.launch {
            val cached = repo.getCachedSchedules()
            if (cached != null) {
                lastSchedules = cached
                applySchedules(cached)
            }
            refresh(initial = true)
        }
    }

    fun selectLocation(type: OutageLocationType) {
        _state.update { it.copy(selectedLocation = type) }
    }

    fun refresh(initial: Boolean = false) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = initial && lastSchedules == null,
                    isRefreshing = !initial || lastSchedules != null,
                    errorMessage = null,
                )
            }
            repo.getSchedules()
                .onSuccess { data ->
                    lastSchedules = data
                    applySchedules(data)
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.message ?: "Не вдалося завантажити графік",
                        )
                    }
                }
        }
    }

    fun openLocationPicker(type: OutageLocationType) {
        _state.update { it.copy(editingLocation = type, catalogError = null) }
        if (_state.value.providers.isEmpty()) {
            loadCatalog(forceRefresh = false)
        }
    }

    fun closeLocationPicker() {
        _state.update { it.copy(editingLocation = null, catalogError = null) }
    }

    fun retryLoadCatalog() {
        loadCatalog(forceRefresh = true)
    }

    fun saveLocation(
        type: OutageLocationType,
        provider: OutageProvider,
        queue: OutageQueue,
    ) {
        repo.saveLocation(type, provider, queue)
        _state.update {
            it.copy(
                editingLocation = null,
                selectedLocation = type,
            )
        }
        refresh(initial = false)
    }

    private fun loadCatalog(forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingCatalog = true, catalogError = null) }
            repo.getCatalog(forceRefresh = forceRefresh)
                .onSuccess { catalog ->
                    _state.update {
                        it.copy(
                            isLoadingCatalog = false,
                            providers = catalog.providers,
                            queues = catalog.queues,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoadingCatalog = false,
                            catalogError = err.message ?: "Не вдалося завантажити список обленерго",
                        )
                    }
                }
        }
    }

    private fun applySchedules(data: OutageRepository.SchedulesData) {
        val homeCfg = repo.homeConfig.value
        val schoolCfg = repo.schoolConfig.value
        _state.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isOfflineCache = data.isFromCache,
                savedAtMs = data.savedAtMs,
                errorMessage = null,
                homeState = buildLocationState(homeCfg, data),
                schoolState = buildLocationState(schoolCfg, data),
            )
        }
    }

    private fun buildLocationState(
        config: OutageLocationConfig,
        data: OutageRepository.SchedulesData,
    ): LocationOutageState {
        if (!config.isConfigured) {
            return LocationOutageState(config = config)
        }

        val todayDate = LocalDate.now(OutageRepository.KYIV_ZONE)
        val tomorrowDate = todayDate.plusDays(1)
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val todayStr = todayDate.format(fmt)
        val tomorrowStr = tomorrowDate.format(fmt)

        val queueEvents = data.events.filter { it.queueGuid == config.queueGuid }
        val todayEvents = queueEvents.filter { it.date == todayStr }
        val tomorrowEvents = queueEvents.filter { it.date == tomorrowStr }

        val providerGuid = config.providerGuid.orEmpty()
        val todayPublished = providerGuid in data.todayProviders || todayEvents.isNotEmpty()
        val tomorrowPublished = providerGuid in data.tomorrowProviders || tomorrowEvents.isNotEmpty()

        val todaySchedule = DayOutageSchedule(
            date = todayStr,
            intervals = todayEvents,
            isPublished = todayPublished,
        )
        val tomorrowSchedule = DayOutageSchedule(
            date = tomorrowStr,
            intervals = tomorrowEvents,
            isPublished = tomorrowPublished,
        )

        val now = LocalTime.now(OutageRepository.KYIV_ZONE)
        val nowMin = now.hour * 60 + now.minute

        val activeInterval = todayEvents.firstOrNull { ev ->
            val startMin = parseMinutes(ev.startTime) ?: return@firstOrNull false
            val endMin = parseMinutes(ev.endTime, isEnd = true) ?: return@firstOrNull false
            nowMin in startMin until endMin && (ev.state == OutageSlotState.OFF || ev.state == OutageSlotState.MAYBE)
        }

        val currentState = when {
            activeInterval != null -> activeInterval.state
            todayPublished -> OutageSlotState.ON
            else -> OutageSlotState.UNKNOWN
        }

        val nextChangeTime: String?
        val nextChangeState: OutageSlotState?

        if (activeInterval != null) {
            nextChangeTime = activeInterval.endTime
            nextChangeState = OutageSlotState.ON
        } else {
            val nextToday = todayEvents.firstOrNull { ev ->
                val startMin = parseMinutes(ev.startTime) ?: return@firstOrNull false
                startMin > nowMin && (ev.state == OutageSlotState.OFF || ev.state == OutageSlotState.MAYBE)
            }
            if (nextToday != null) {
                nextChangeTime = nextToday.startTime
                nextChangeState = nextToday.state
            } else {
                val firstTomorrow = tomorrowEvents.firstOrNull {
                    it.state == OutageSlotState.OFF || it.state == OutageSlotState.MAYBE
                }
                nextChangeTime = firstTomorrow?.startTime?.let { "завтра о $it" }
                nextChangeState = firstTomorrow?.state
            }
        }

        return LocationOutageState(
            config = config,
            today = todaySchedule,
            tomorrow = tomorrowSchedule,
            currentState = currentState,
            currentIntervalEnd = activeInterval?.endTime,
            nextChangeTime = nextChangeTime,
            nextChangeState = nextChangeState,
        )
    }

    companion object {
        fun parseMinutes(hhmm: String, isEnd: Boolean = false): Int? {
            val parts = hhmm.split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (isEnd && h == 0 && m == 0) return 24 * 60
            return h * 60 + m
        }
    }
}
