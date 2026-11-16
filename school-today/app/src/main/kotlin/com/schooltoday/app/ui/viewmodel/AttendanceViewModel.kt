package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.AttendanceDay
import com.schooltoday.app.model.PeriodRange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Відвідуваність за семестром: дні, присутність і причини пропусків. */
data class AttendanceUiState(
    val periods: List<PeriodRange> = emptyList(),
    val selectedPeriodId: Int? = null,
    val days: List<AttendanceDay> = emptyList(),
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    val total: Int get() = presentCount + absentCount

    /** Відсоток присутності; без даних — null. */
    val presencePercent: Int?
        get() = if (total == 0) null else (presentCount * 100) / total
}

class AttendanceViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private var periods: List<PeriodRange> = emptyList()
    private var allDays: List<AttendanceDay> = emptyList()

    private val _state = MutableStateFlow(AttendanceUiState())
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val snapshot = repository.attendance()
                periods = snapshot.periods
                allDays = snapshot.days
                val preferred = _state.value.selectedPeriodId
                    ?.takeIf { id -> snapshot.periods.any { it.id == id } }
                    ?: currentPeriodId(snapshot.periods)
                _state.value = applyPeriod(preferred)
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectPeriod(periodId: Int) {
        if (periodId == _state.value.selectedPeriodId) return
        _state.value = applyPeriod(periodId)
    }

    /** Поточний семестр — той, у якому ми зараз навчаємося. */
    private fun currentPeriodId(periods: List<PeriodRange>): Int? {
        val today = java.time.LocalDate.now()
        return periods.firstOrNull { it.contains(today) }?.id
            ?: periods.firstOrNull()?.id
    }

    private fun applyPeriod(periodId: Int?): AttendanceUiState {
        val period = periods.firstOrNull { it.id == periodId }
        // Якщо дат у періоді немає, показуємо всі дні — інакше список порожній.
        val days = if (period == null || period.start == null || period.end == null) {
            allDays
        } else {
            allDays.filter { period.contains(it.date) }
        }

        return AttendanceUiState(
            periods = periods,
            selectedPeriodId = periodId,
            days = days,
            presentCount = days.count { it.isPresent },
            absentCount = days.count { !it.isPresent },
            isLoading = false,
        )
    }
}
