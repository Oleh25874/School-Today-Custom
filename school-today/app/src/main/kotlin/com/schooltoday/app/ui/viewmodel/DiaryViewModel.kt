package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.StudyPeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Стан щоденника: семестри з сервера, предмети обраного семестру зі зведенням
 * і розгорнутий предмет (якщо є).
 */
data class DiaryUiState(
    val periods: List<StudyPeriod> = emptyList(),
    val selectedPeriodId: Int? = null,
    val subjects: List<DisciplineDiary> = emptyList(),
    val expandedId: Int = -1,
    val average: Double = 0.0,
    val marksCount: Int = 0,
    val missedCount: Int = 0,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Середній бал одним рядком; без оцінок — «—». */
    val averageLabel: String
        get() = if (marksCount == 0) {
            "—"
        } else {
            String.format(Locale.forLanguageTag("uk"), "%.1f", average)
        }
}

class DiaryViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private var snapshot: DiarySnapshot? = null

    private val _state = MutableStateFlow(DiaryUiState())
    val state: StateFlow<DiaryUiState> = _state.asStateFlow()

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
                val data = repository.diaries()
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

    fun toggleSubject(id: Int) {
        val current = _state.value.expandedId
        _state.value = _state.value.copy(expandedId = if (current == id) -1 else id)
    }

    /** Фільтрує оцінки за семестром і рахує зведення в одному місці. */
    private fun applyPeriod(periodId: Int?, data: DiarySnapshot): DiaryUiState {
        val subjects = periodId?.let { data.forPeriod(it) }.orEmpty()
        val marks = subjects.flatMap { it.numericMarks }

        return DiaryUiState(
            periods = data.periods,
            selectedPeriodId = periodId,
            subjects = subjects,
            expandedId = _state.value.expandedId.takeIf { id -> subjects.any { it.id == id } } ?: -1,
            average = if (marks.isEmpty()) 0.0 else marks.average(),
            marksCount = marks.size,
            missedCount = subjects.sumOf { it.missedLessons },
            isLoading = false,
        )
    }
}

/** Значення для бейджа середнього балу предмета. */
fun DisciplineDiary.averageToneValue(): String? {
    val numeric = numericMarks
    if (numeric.isEmpty()) return null
    return numeric.average().roundToInt().toString()
}
