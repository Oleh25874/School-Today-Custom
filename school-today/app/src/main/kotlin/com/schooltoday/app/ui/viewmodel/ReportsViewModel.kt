package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.PeriodRange
import com.schooltoday.app.model.ReportTypeOption
import com.schooltoday.app.model.SchoolReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Табелі й свідоцтва: документи школи з фільтрами за типом і семестром. */
data class ReportsUiState(
    val periods: List<PeriodRange> = emptyList(),
    val selectedPeriodId: Int? = null,
    val reportTypes: List<ReportTypeOption> = emptyList(),
    /** null — показувати всі типи. */
    val selectedTypeId: Int? = null,
    val reports: List<SchoolReport> = emptyList(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
)

class ReportsViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private var periods: List<PeriodRange> = emptyList()
    private var types: List<ReportTypeOption> = emptyList()
    private var allReports: List<SchoolReport> = emptyList()

    private val _state = MutableStateFlow(ReportsUiState())
    val state: StateFlow<ReportsUiState> = _state.asStateFlow()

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
                val snapshot = repository.reports()
                periods = snapshot.periods
                types = snapshot.reportTypes
                allReports = snapshot.reports
                // Не відфільровуємо за семестром за замовчуванням — показуємо всі
                // звіти з усіх навчальних років. Користувач може відфільтрувати
                // період вручну через PeriodSelector.
                _state.value = applyFilters(null, _state.value.selectedTypeId)
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectPeriod(periodId: Int?) {
        if (periodId == _state.value.selectedPeriodId) return
        _state.value = applyFilters(periodId, _state.value.selectedTypeId)
    }

    fun selectType(typeId: Int?) {
        if (typeId == _state.value.selectedTypeId) return
        _state.value = applyFilters(_state.value.selectedPeriodId, typeId)
    }

    private fun currentPeriodId(periods: List<PeriodRange>): Int? {
        val today = java.time.LocalDate.now()
        return periods.firstOrNull { it.contains(today) }?.id
            ?: periods.firstOrNull()?.id
    }

    private fun applyFilters(periodId: Int?, typeId: Int?): ReportsUiState {
        val period = periods.firstOrNull { it.id == periodId }
        val reports = allReports.filter { report ->
            val byType = typeId == null || report.reportTypeId == typeId
            val byPeriod = period == null || period.start == null || period.end == null ||
                period.contains(report.date)
            byType && byPeriod
        }

        return ReportsUiState(
            periods = periods,
            selectedPeriodId = periodId,
            reportTypes = types,
            selectedTypeId = typeId,
            reports = reports,
            isLoading = false,
        )
    }
}
