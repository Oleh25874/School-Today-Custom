package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Стан екрана зміни даних облікового запису. */
data class AccountUiState(
    val email: String = "",
    val isLoading: Boolean = false,
    val isUpdating: Boolean = false,
    val updated: Boolean = false,
    val error: DataError? = null,
)

class AccountViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        _state.value = _state.value.copy(email = session?.email.orEmpty())
    }

    fun update(email: String?, password: String?) {
        _state.value = _state.value.copy(isUpdating = true, error = null, updated = false)
        launchData {
            try {
                val ok = repository.updateUser(email, password)
                _state.value = _state.value.copy(
                    isUpdating = false,
                    updated = ok,
                    email = email ?: _state.value.email,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isUpdating = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }
}
