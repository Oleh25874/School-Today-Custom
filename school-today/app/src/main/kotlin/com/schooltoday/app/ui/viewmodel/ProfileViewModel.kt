package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.settings.SecondScheduleConfig
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.toProgress
import java.time.LocalDate
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class ProfileUiState(
    val session: Session? = null,
    val profile: UserProfile? = null,
    val isLoading: Boolean = false,
    val error: DataError? = null,
    val secondScheduleEnabled: Boolean = true,
    val secondScheduleTitle: String = SecondScheduleConfig.DEFAULT_TITLE,
    val classroomEnabled: Boolean = true,
    val classroomAccountIndex: Int = 0,
)

/** Профіль: хто ввійшов, які діти доступні, вихід. */
class ProfileViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val secondScheduleStore = container.secondScheduleStore
    private val classroomSettingsStore = container.classroomSettingsStore

    private val _state = MutableStateFlow(
        ProfileUiState(
            session = container.auth.session.value,
            secondScheduleEnabled = secondScheduleStore.config.value.enabled,
            secondScheduleTitle = secondScheduleStore.config.value.title,
            classroomEnabled = classroomSettingsStore.enabled.value,
            classroomAccountIndex = classroomSettingsStore.accountIndex.value,
        ),
    )
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        observeSession()
        launchData {
            secondScheduleStore.config.collect { cfg ->
                _state.value = _state.value.copy(
                    secondScheduleEnabled = cfg.enabled,
                    secondScheduleTitle = cfg.title,
                )
            }
        }
        launchData {
            classroomSettingsStore.enabled.collect { enabled ->
                _state.value = _state.value.copy(classroomEnabled = enabled)
            }
        }
        launchData {
            classroomSettingsStore.accountIndex.collect { idx ->
                _state.value = _state.value.copy(classroomAccountIndex = idx)
            }
        }
    }

    override fun onSessionChanged(session: Session?) {
        if (session == null) {
            _state.value = ProfileUiState()
            return
        }
        // Об'єднуємо поточний стан з новою сесією, щоб не втратити profile,
        // якщо він вже завантажений.
        _state.value = _state.value.copy(session = session, isLoading = true, error = null)
        launchData {
            try {
                val profile = repository.profile()
                _state.value = _state.value.copy(profile = profile, isLoading = false)
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    fun selectPupil(pupilId: Int) {
        container.auth.selectPupil(pupilId)
    }

    fun signOut() {
        launchData {
            _state.value = _state.value.copy(isLoading = true)
            runCatching { container.auth.signOut() }
        }
    }

    fun setSecondScheduleEnabled(enabled: Boolean) {
        secondScheduleStore.setEnabled(enabled)
    }

    fun setSecondScheduleTitle(title: String) {
        secondScheduleStore.setTitle(title)
    }

    fun setClassroomEnabled(enabled: Boolean) {
        classroomSettingsStore.setEnabled(enabled)
    }

    fun setClassroomAccountIndex(index: Int) {
        classroomSettingsStore.setAccountIndex(index)
    }
}

/** Стан головної: ім'я для привітання й живий огляд дня. */
@Immutable
data class HomeUiState(
    val name: String = "",
    val news: List<NewsItem> = emptyList(),
    val todayLessons: List<Lesson> = emptyList(),
    val tomorrowLessonsCount: Int = 0,
    val pendingHomeworkCount: Int = 0,
    val averageGradeLabel: String = "",
    val isSignedIn: Boolean = false,
    val showSecondSchedule: Boolean = true,
    val secondScheduleTitle: String = SecondScheduleConfig.DEFAULT_TITLE,
)

class HomeViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val secondScheduleStore = container.secondScheduleStore

    private val _state = MutableStateFlow(
        HomeUiState(
            showSecondSchedule = secondScheduleStore.config.value.enabled,
            secondScheduleTitle = secondScheduleStore.config.value.title,
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        observeSession()
        launchData {
            secondScheduleStore.config.collect { cfg ->
                _state.value = _state.value.copy(
                    showSecondSchedule = cfg.enabled,
                    secondScheduleTitle = cfg.title,
                )
            }
        }
    }

    override fun onSessionChanged(session: Session?) {
        if (session == null) {
            _state.value = HomeUiState(
                showSecondSchedule = secondScheduleStore.config.value.enabled,
                secondScheduleTitle = secondScheduleStore.config.value.title,
            )
            return
        }
        val pupilId = session.selectedPupilId
        _state.value = _state.value.copy(
            name = session.selectedPupil?.name
                ?.let { it.trim().split("\\s+".toRegex()).getOrNull(1) }
                ?: session.name.trim().split("\\s+".toRegex()).getOrNull(1)
                ?: session.name.substringBefore(' '),
            isSignedIn = true,
        )
        launchData {
            val today = LocalDate.now()
            val tomorrow = today.plusDays(1)
            val todayLessons = if (pupilId != null) {
                runCatching { repository.daybook(pupilId, today) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val tomorrowCount = if (pupilId != null) {
                runCatching { repository.daybook(pupilId, tomorrow).size }.getOrDefault(0)
            } else {
                0
            }
            val pendingHw = runCatching { repository.homeworks() }
                .getOrDefault(emptyList())
                .count { !it.isCompleted && it.dueDate >= today }
            val avgLabel = runCatching { repository.diaries().toProgress() }
                .getOrNull()
                ?.takeIf { !it.hideAverage && it.average != null }
                ?.averageLabel
                .orEmpty()
            val news = runCatching { repository.news(3) }.getOrDefault(emptyList())

            _state.value = _state.value.copy(
                news = news,
                todayLessons = todayLessons,
                tomorrowLessonsCount = tomorrowCount,
                pendingHomeworkCount = pendingHw,
                averageGradeLabel = avgLabel,
            )
        }
    }
}
