package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.Lesson
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

/** Скільки днів до обраної дати завантажуємо, щоб знайти `L_{i-1}`. */
private const val HOMEWORK_LOOKBACK_DAYS = 14L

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
        val selectedDate = _state.value.selectedDate
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val lessons = loadDayWithHomework(pupilId, selectedDate)
                // Поки вантажили, користувач міг перегорнути день — не перетираємо новий.
                if (_state.value.selectedDate == selectedDate) {
                    _state.value = _state.value.copy(
                        lessons = lessons,
                        isLoading = false,
                    )
                }
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    /**
     * Уроки обраного дня + 14 попередніх днів. Для кожного уроку `L_i`
     * «на цей урок» беремо `L_{i-1}.homework` того самого предмета: сервер
     * зберігає видане завдання в уроці, на якому його задали.
     */
    private suspend fun loadDayWithHomework(pupilId: Int, date: LocalDate): List<Lesson> =
        coroutineScope {
            val selectedDeferred = async { repository.daybook(pupilId, date) }
            val historyDeferred = (1..HOMEWORK_LOOKBACK_DAYS).map { offset ->
                async {
                    runCatching { repository.daybook(pupilId, date.minusDays(offset)) }
                        .getOrDefault(emptyList())
                }
            }
            val selected = selectedDeferred.await()
            val history = historyDeferred.awaitAll().flatten()
            resolveHomeworkDue(selected, history, date)
        }

    private fun resolveHomeworkDue(
        lessons: List<Lesson>,
        history: List<Lesson>,
        date: LocalDate,
    ): List<Lesson> {
        val past = history.filter { lesson ->
            val lessonDate = lesson.date ?: return@filter false
            lessonDate.isBefore(date)
        }
        return lessons.map { lesson ->
            val previous = past
                .filter { normalizeSubject(it.subject) == normalizeSubject(lesson.subject) }
                .maxWithOrNull(compareBy({ it.date }, { it.timeStart }))
            lesson.copy(
                homeworkDue = previous?.homework?.takeIf { it.isNotBlank() },
            )
        }
    }

    private fun normalizeSubject(subject: String): String =
        subject.trim().lowercase(UkLocale).replace("\\s+".toRegex(), " ")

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
