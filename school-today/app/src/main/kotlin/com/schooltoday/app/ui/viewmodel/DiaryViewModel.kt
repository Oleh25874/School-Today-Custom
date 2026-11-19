package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.Lesson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val UkLocale = Locale.forLanguageTag("uk")
private val WeekdayFormat = DateTimeFormatter.ofPattern("EEEE", UkLocale)
private val DayMonthFormat = DateTimeFormatter.ofPattern("d MMMM", UkLocale)

/**
 * Стан щоденника: уроки обраного дня із поточною датою та навігацією `<` / `>`.
 */
@Immutable
data class DiaryUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val lessons: List<Lesson> = emptyList(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Заголовок дати українською: «субота, 14 листопада». */
    val dateHeader: String
        get() = selectedDate.format(WeekdayFormat) + ", " + selectedDate.format(DayMonthFormat)
}

class DiaryViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(DiaryUiState())
    val state: StateFlow<DiaryUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        val pupilId = container.auth.session.value?.selectedPupilId ?: return
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val lessons = repository.daybook(pupilId, _state.value.selectedDate)
                _state.value = _state.value.copy(
                    lessons = lessons,
                    isLoading = false,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectDay(offsetDays: Long) {
        val newDate = _state.value.selectedDate.plus(offsetDays, ChronoUnit.DAYS)
        _state.value = _state.value.copy(selectedDate = newDate, isLoading = true, error = null)
        load()
    }

    fun today() {
        _state.value = _state.value.copy(selectedDate = LocalDate.now(), isLoading = true, error = null)
        load()
    }
}
