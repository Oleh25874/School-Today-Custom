package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ProfileUiState(
    val session: Session? = null,
    val profile: UserProfile? = null,
    val isLoading: Boolean = false,
    val error: DataError? = null,
)

/** Профіль: хто ввійшов, які діти доступні, вихід. */
class ProfileViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(ProfileUiState(session = container.auth.session.value))
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        observeSession()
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
}

/** Стан головної: ім'я для привітання й короткий огляд дня. */
data class HomeUiState(
    val name: String = "",
    val lessons: List<com.schooltoday.app.model.Lesson> = emptyList(),
    val homeworkCount: Int = 0,
    val news: List<NewsItem> = emptyList(),
    val isSignedIn: Boolean = false,
)

class HomeViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        if (session == null) {
            _state.value = HomeUiState()
            return
        }
        _state.value = _state.value.copy(
            name = session.name.substringBefore(' ').ifBlank {
                session.selectedPupil?.name?.substringBefore(' ').orEmpty()
            },
            isSignedIn = true,
        )
        launchData {
            // Розклад і новини незалежні — вантажимо паралельно.
            coroutineScope {
                val weekRequest = async {
                    runCatching { repository.weekSchedule() }.getOrDefault(emptyList())
                }
                val newsRequest = async {
                    runCatching { repository.news(3) }.getOrDefault(emptyList())
                }
                val week = weekRequest.await()
                val today = week.firstOrNull { it.date == java.time.LocalDate.now() }?.lessons
                _state.value = _state.value.copy(
                    lessons = today.orEmpty(),
                    homeworkCount = week.sumOf { day ->
                        day.lessons.count { !it.homework.isNullOrBlank() }
                    },
                    news = newsRequest.await(),
                )
            }
        }
    }
}
