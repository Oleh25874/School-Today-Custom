package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Стан екрана сповіщень. */
data class NotificationsUiState(
    val notifications: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val error: DataError? = null,
)

class NotificationsViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        _state.value = _state.value.copy(isLoading = true, error = null)
        launchData {
            try {
                _state.value = NotificationsUiState(
                    notifications = repository.parentNotifications(),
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
}
