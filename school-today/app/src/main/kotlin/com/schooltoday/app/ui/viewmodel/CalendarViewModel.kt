package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.DaySchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** Розклад на тиждень плюс день, який зараз відкритий. */
data class CalendarUiState(
    val days: List<DaySchedule> = emptyList(),
    val selectedIndex: Int = 0,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Перше завантаження: показати індикатор замість порожнього екрана. */
    val isInitialLoading: Boolean get() = days.isEmpty() && isLoading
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
                _state.value = CalendarUiState(
                    days = days,
                    selectedIndex = if (today >= 0) today else 0,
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
