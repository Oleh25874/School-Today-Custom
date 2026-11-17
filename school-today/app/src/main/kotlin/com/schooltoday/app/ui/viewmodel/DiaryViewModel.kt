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
import java.time.temporal.ChronoUnit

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
        get() {
            val uk = java.util.Locale.forLanguageTag("uk")
            val dayOfWeek = when (selectedDate.dayOfWeek) {
                java.time.DayOfWeek.MONDAY -> "понеділок"
                java.time.DayOfWeek.TUESDAY -> "вівторок"
                java.time.DayOfWeek.WEDNESDAY -> "середа"
                java.time.DayOfWeek.THURSDAY -> "четвер"
                java.time.DayOfWeek.FRIDAY -> "п’ятниця"
                java.time.DayOfWeek.SATURDAY -> "субота"
                java.time.DayOfWeek.SUNDAY -> "неділя"
            }
            val month = when (selectedDate.month) {
                java.time.Month.JANUARY -> "січня"
                java.time.Month.FEBRUARY -> "лютого"
                java.time.Month.MARCH -> "березня"
                java.time.Month.APRIL -> "квітня"
                java.time.Month.MAY -> "травня"
                java.time.Month.JUNE -> "червня"
                java.time.Month.JULY -> "липня"
                java.time.Month.AUGUST -> "серпня"
                java.time.Month.SEPTEMBER -> "вересня"
                java.time.Month.OCTOBER -> "жовтня"
                java.time.Month.NOVEMBER -> "листопада"
                java.time.Month.DECEMBER -> "грудня"
            }
            return "$dayOfWeek, ${selectedDate.dayOfMonth} $month"
        }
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
