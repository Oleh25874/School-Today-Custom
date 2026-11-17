package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.NewsItem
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
@Immutable
data class HomeUiState(
    val name: String = "",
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
            name = session.selectedPupil?.name
                ?.let { it.trim().split("\\s+".toRegex()).getOrNull(1) }
                ?: session.name.trim().split("\\s+".toRegex()).getOrNull(1)
                ?: session.name.substringBefore(' '),
            isSignedIn = true,
        )
        launchData {
            // Новини завантажуємо окремо; розклад більше не потрібен на головному екрані.
            runCatching { repository.news(3) }.getOrDefault(emptyList()).let { news ->
                _state.value = _state.value.copy(news = news)
            }
        }
    }
}
