package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Стан екрана підключення дитини. */
data class ConnectChildUiState(
    val isConnecting: Boolean = false,
    val connected: Boolean = false,
    val error: DataError? = null,
)

class ConnectChildViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(ConnectChildUiState())
    val state: StateFlow<ConnectChildUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        // Nothing to do on session change for connect child screen
    }

    fun connect(code: String) {
        _state.value = _state.value.copy(isConnecting = true, error = null, connected = false)
        launchData {
            try {
                val ok = repository.connectUser(code)
                _state.value = _state.value.copy(
                    isConnecting = false,
                    connected = ok,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isConnecting = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }
}
