package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.MarkBucketCount
import com.schooltoday.app.model.ProgressSnapshot
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.model.SubjectProgress
import com.schooltoday.app.model.toProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * «Успішність»: середні бали, розподіл оцінок і відвідуваність за семестрами.
 * Дані ті самі, що й у щоденнику (`GetPupilProgress`), тож окремий запит не
 * потрібен — лічильники перераховуються на місці.
 */
data class ProgressUiState(
    val periods: List<StudyPeriod> = emptyList(),
    val selectedPeriodId: Int? = null,
    val subjects: List<SubjectProgress> = emptyList(),
    val buckets: List<MarkBucketCount> = emptyList(),
    val average: Double? = null,
    val averageLabel: String = "—",
    val marksCount: Int = 0,
    val missedCount: Int = 0,
    val attendance: Double? = null,
    val hideAverage: Boolean = false,
    val isAccumulating: Boolean = false,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    val isInitialLoading: Boolean get() = isLoading && periods.isEmpty() && subjects.isEmpty()
}

class ProgressViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private var snapshot: ProgressSnapshot? = null

    private val _state = MutableStateFlow(ProgressUiState())
    val state: StateFlow<ProgressUiState> = _state.asStateFlow()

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
                val data = repository.diaries().toProgress()
                snapshot = data
                val preferred = _state.value.selectedPeriodId
                    ?.takeIf { id -> data.periods.any { it.id == id } }
                    ?: data.currentPeriodId
                    ?: data.periods.lastOrNull()?.id
                _state.value = applyPeriod(preferred, data)
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectPeriod(periodId: Int) {
        val data = snapshot ?: return
        if (periodId == _state.value.selectedPeriodId) return
        _state.value = applyPeriod(periodId, data)
    }

    /** Перераховує підсумки для обраного семестру. */
    private fun applyPeriod(periodId: Int?, data: ProgressSnapshot): ProgressUiState {
        val subjects = periodId?.let { id ->
            data.subjects.filter { it.periodId == id }
        }.orEmpty()

        val marksCount = subjects.sumOf { it.marksCount }
        val weighted = subjects.filter { it.average != null && it.marksCount > 0 }
        val average = when {
            weighted.isNotEmpty() ->
                weighted.sumOf { it.average!! * it.marksCount } / weighted.sumOf { it.marksCount }
            subjects.any { it.average != null } ->
                subjects.mapNotNull { it.average }.average()
            else -> null
        }
        val attendanceValues = subjects.mapNotNull { it.attendance }

        return ProgressUiState(
            periods = data.periods,
            selectedPeriodId = periodId,
            subjects = subjects.sortedByDescending { it.average ?: -1.0 },
            buckets = subjects.flatMap { it.buckets }
                .groupingBy { it.bucket }
                .eachCount()
                .map { (bucket, count) -> MarkBucketCount(bucket, count) }
                .sortedByDescending { it.count },
            average = average,
            averageLabel = average?.let {
                String.format(java.util.Locale.forLanguageTag("uk"), "%.1f", it)
            } ?: "—",
            marksCount = marksCount,
            missedCount = subjects.sumOf { it.missedCount },
            attendance = attendanceValues.takeIf { it.isNotEmpty() }?.average(),
            hideAverage = data.hideAverage,
            isAccumulating = data.isAccumulating,
            isLoading = false,
        )
    }
}
