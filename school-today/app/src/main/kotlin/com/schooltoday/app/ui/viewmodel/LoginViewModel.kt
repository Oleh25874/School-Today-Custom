package com.schooltoday.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.auth.AuthResult
import com.schooltoday.app.data.remote.TwoFactorMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Крок входу: пароль, код 2FA або вже готово. */
enum class LoginStep { Credentials, Code, Done }

data class LoginUiState(
    val step: LoginStep = LoginStep.Credentials,
    val email: String = "",
    val password: String = "",
    val code: String = "",
    val codeMethod: TwoFactorMethod = TwoFactorMethod.Unknown,
    val isLoading: Boolean = false,
    val error: DataError? = null,
    val errorMessage: String? = null,
)

/**
 * Вхід: `POST /api/Security/SignIn`. Якщо сервер відповідає `TwoFactorRequired`,
 * показуємо крок із кодом і повторюємо вхід із `TotpCode`.
 */
class LoginViewModel(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun setEmail(value: String) {
        _state.value = _state.value.copy(email = value, error = null, errorMessage = null)
    }

    fun setPassword(value: String) {
        _state.value = _state.value.copy(password = value, error = null, errorMessage = null)
    }

    fun setCode(value: String) {
        _state.value = _state.value.copy(
            code = value.filter { it.isDigit() }.take(6),
            error = null,
            errorMessage = null,
        )
    }

    fun submit() {
        val state = _state.value
        if (state.isLoading) return

        val identifier = state.email.trim()
        val password = state.password
        val code = state.code.takeIf { state.step == LoginStep.Code }

        viewModelScope.launch {
            _state.value = state.copy(isLoading = true, error = null, errorMessage = null)
            when (val result = auth.signIn(identifier, password, code)) {
                is AuthResult.SignedIn -> _state.value = _state.value.copy(
                    step = LoginStep.Done,
                    isLoading = false,
                )

                is AuthResult.CodeRequired -> _state.value = _state.value.copy(
                    step = LoginStep.Code,
                    codeMethod = result.method,
                    isLoading = false,
                )

                is AuthResult.Failed -> _state.value = _state.value.copy(
                    isLoading = false,
                    error = result.error,
                    errorMessage = result.message,
                    // Код уже ввели — лишаємось на кроці коду, щоб виправити.
                    code = if (code != null) "" else _state.value.code,
                )
            }
        }
    }

    fun backToCredentials() {
        _state.value = _state.value.copy(
            step = LoginStep.Credentials,
            code = "",
            error = null,
            errorMessage = null,
        )
    }
}
