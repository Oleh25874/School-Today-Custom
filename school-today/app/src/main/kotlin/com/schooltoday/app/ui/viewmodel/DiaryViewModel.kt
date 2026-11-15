package com.schooltoday.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.repository.SchoolRepository
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.Period
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Стан щоденника: обраний семестр, предмети цього семестру зі зведенням
 * і розгорнутий предмет (якщо є).
 */
data class DiaryUiState(
    val period: Period = Period.FirstSemester,
    val subjects: List<DisciplineDiary> = emptyList(),
    val expandedId: Int = -1,
    val average: Double = 0.0,
    val marksCount: Int = 0,
    val missedCount: Int = 0,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Середній бал одним рядком; порожній щоденник дає «—». */
    val averageLabel: String
        get() = if (marksCount == 0) {
            "—"
        } else {
            String.format(Locale.forLanguageTag("uk"), "%.1f", average)
        }
}

class DiaryViewModel(
    private val repository: SchoolRepository,
) : ViewModel() {

    private var allDiaries: List<DisciplineDiary> = emptyList()

    private val _state = MutableStateFlow(DiaryUiState())
    val state: StateFlow<DiaryUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                allDiaries = repository.diaries()
                _state.value = applyPeriod(_state.value.period)
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectPeriod(period: Period) {
        if (period == _state.value.period && !_state.value.isLoading) return
        _state.value = applyPeriod(period)
    }

    fun toggleSubject(id: Int) {
        val current = _state.value.expandedId
        _state.value = _state.value.copy(expandedId = if (current == id) -1 else id)
    }

    /** Фільтрує оцінки за семестром і рахує зведення в одному місці. */
    private fun applyPeriod(period: Period): DiaryUiState {
        val subjects = allDiaries
            .map { diary -> diary.copy(marks = diary.marks.filter { it.date.inPeriod(period) }) }
            .filter { it.marks.isNotEmpty() }

        val marks = subjects.flatMap { it.marks }.mapNotNull { it.value.toIntOrNull() }

        return DiaryUiState(
            period = period,
            subjects = subjects,
            expandedId = _state.value.expandedId.takeIf { id -> subjects.any { it.id == id } } ?: -1,
            average = if (marks.isEmpty()) 0.0 else marks.average(),
            marksCount = marks.size,
            missedCount = subjects.sumOf { it.missedLessons },
            isLoading = false,
        )
    }
}

/**
 * Межі семестрів беремо від поточного календарного року:
 * I семестр — вересень–грудень, II — січень–травень.
 */
fun LocalDate.inPeriod(period: Period): Boolean {
    val year = LocalDate.now().year
    return when (period) {
        Period.FirstSemester -> !isBefore(LocalDate.of(year, 9, 1)) && !isAfter(LocalDate.of(year, 12, 31))
        Period.SecondSemester -> !isBefore(LocalDate.of(year, 1, 1)) && !isAfter(LocalDate.of(year, 5, 31))
        Period.Year -> true
    }
}

/** Середня оцінка для бейджа предмета. */
fun DisciplineDiary.averageToneValue(): String? {
    val numeric = marks.mapNotNull { it.value.toIntOrNull() }
    if (numeric.isEmpty()) return null
    return numeric.average().roundToInt().toString()
}
