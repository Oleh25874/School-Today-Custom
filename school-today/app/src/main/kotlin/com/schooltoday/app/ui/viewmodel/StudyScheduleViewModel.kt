package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.DaySchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Розклад обраної дитини на тиждень — лише уроки, без подій календаря.
 * Окремий екран у «Навчанні», щоб не тягнути зайвий запит `calendarEvents`.
 */
@Immutable
data class StudyScheduleUiState(
    val days: List<DaySchedule> = emptyList(),
    val selectedIndex: Int = 0,
    val weekStart: LocalDate = LocalDate.now()
        .with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)),
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Перше завантаження: показати індикатор замість порожнього екрана. */
    val isInitialLoading: Boolean get() = days.isEmpty() && isLoading
}

class StudyScheduleViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(StudyScheduleUiState())
    val state: StateFlow<StudyScheduleUiState> = _state.asStateFlow()

    init {
        observeSession()
        // Після входу сесія й джерело даних змінюються майже одночасно.
        // Якщо спрацював лише колбек сесії, екран міг завантажитися ще з
        // гостьового репозиторія — тому окремо реагуємо на перемикання.
        viewModelScope.launch {
            container.repository.drop(1).collect { load() }
        }
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        loadWeek(_state.value.weekStart)
    }

    fun loadWeek(weekStart: LocalDate) {
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val days = repository.weekScheduleFor(weekStart)
                    .map { daySchedule ->
                        daySchedule.copy(
                            lessons = daySchedule.lessons.filter { lesson ->
                                lesson.date?.isEqual(daySchedule.date) == true
                            },
                        )
                    }
                val today = days.indexOfFirst { it.date == LocalDate.now() }
                _state.value = StudyScheduleUiState(
                    days = days,
                    selectedIndex = if (today >= 0) today else 0,
                    weekStart = weekStart,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun navigateWeek(offsetWeeks: Long) {
        loadWeek(_state.value.weekStart.plus(offsetWeeks, ChronoUnit.WEEKS))
    }

    fun selectDay(index: Int) {
        _state.value = _state.value.copy(selectedIndex = index)
    }
}
