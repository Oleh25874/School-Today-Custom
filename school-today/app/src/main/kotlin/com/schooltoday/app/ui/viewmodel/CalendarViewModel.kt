package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.DaySchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Розклад на тиждень, відкритий день і події календаря. */
@Immutable
data class CalendarUiState(
    val days: List<DaySchedule> = emptyList(),
    val selectedIndex: Int = 0,
    val events: List<CalendarEvent> = emptyList(),
    val weekStart: LocalDate = LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)),
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Перше завантаження: показати індикатор замість порожнього екрана. */
    val isInitialLoading: Boolean get() = days.isEmpty() && isLoading

    /** Події тільки на сьогодні. */
    val upcomingEvents: List<CalendarEvent>
        get() {
            val today = LocalDate.now()
            return events
                .filter { it.date == today }
                .sortedBy { it.date }
        }
}

class CalendarViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        loadWeek(state.value.weekStart)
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
                            }
                        )
                    }
                val today = days.indexOfFirst { it.date == LocalDate.now() }
                val events = runCatching { repository.calendarEvents() }.getOrDefault(emptyList())
                _state.value = CalendarUiState(
                    days = days,
                    selectedIndex = if (today >= 0) today else 0,
                    events = events,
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
        val newWeekStart = state.value.weekStart.plus(offsetWeeks, ChronoUnit.WEEKS)
        loadWeek(newWeekStart)
    }

    fun selectDay(index: Int) {
        _state.value = _state.value.copy(selectedIndex = index)
    }
}
