package com.schooltoday.app.ui.viewmodel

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

/** Розклад на тиждень, відкритий день і події календаря. */
data class CalendarUiState(
    val days: List<DaySchedule> = emptyList(),
    val selectedIndex: Int = 0,
    val events: List<CalendarEvent> = emptyList(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Перше завантаження: показати індикатор замість порожнього екрана. */
    val isInitialLoading: Boolean get() = days.isEmpty() && isLoading

    /** Події, що ще не минули — саме їх цікавить батьків. */
    val upcomingEvents: List<CalendarEvent>
        get() {
            val today = LocalDate.now()
            return events
                .filter { it.date == null || !it.date.isBefore(today) }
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
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val days = repository.weekSchedule()
                val today = days.indexOfFirst { it.date == LocalDate.now() }
                // Події — окремий запит: якщо він впаде, розклад лишається видимим.
                val events = runCatching { repository.calendarEvents() }.getOrDefault(emptyList())
                _state.value = CalendarUiState(
                    days = days,
                    selectedIndex = if (today >= 0) today else 0,
                    events = events,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectDay(index: Int) {
        _state.value = _state.value.copy(selectedIndex = index)
    }
}
