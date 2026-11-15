package com.schooltoday.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.repository.SchoolRepository
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.DaySchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

class CalendarViewModel(
    private val repository: SchoolRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val days = repository.weekSchedule()
                // Відкриваємо сьогоднішній день, якщо він є в тижні.
                val today = days.indexOfFirst { it.date == java.time.LocalDate.now() }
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
