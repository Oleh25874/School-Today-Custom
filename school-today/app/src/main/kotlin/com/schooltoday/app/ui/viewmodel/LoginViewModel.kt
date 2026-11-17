package com.schooltoday.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.auth.AuthResult
import com.schooltoday.app.data.remote.TwoFactorMethod
import com.schooltoday.app.model.School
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
    val selectedSchool: School? = null,
    val selectedRegion: String? = null,
    val rememberMe: Boolean = true,
    val schools: List<School> = emptyList(),
    val schoolsLoading: Boolean = false,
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

    fun setSchool(school: School?) {
        _state.value = _state.value.copy(
            selectedSchool = school,
            error = null,
            errorMessage = null,
        )
    }

    fun setRegion(region: String?) {
        _state.value = _state.value.copy(
            selectedRegion = region,
            error = null,
            errorMessage = null,
        )
    }

    fun setRememberMe(value: Boolean) {
        _state.value = _state.value.copy(
            rememberMe = value,
            error = null,
            errorMessage = null,
        )
    }

    /** Завантажує реальний список шкіл з `GET api/App/GetSchools`. */
    fun loadSchools() {
        if (_state.value.schools.isNotEmpty() || _state.value.schoolsLoading) return

        viewModelScope.launch {
            _state.value = _state.value.copy(schoolsLoading = true, error = null, errorMessage = null)
            try {
                val schools = auth.api.getSchools()
                _state.value = _state.value.copy(schools = schools, schoolsLoading = false)
            } catch (error: Throwable) {
                _state.value = _state.value.copy(schoolsLoading = false, error = error.toDataError())
            }
        }
    }

    fun submit() {
        val state = _state.value
        if (state.isLoading) return

        val identifier = state.email.trim()
        val password = state.password
        val code = state.code.takeIf { state.step == LoginStep.Code }

        viewModelScope.launch {
            _state.value = state.copy(isLoading = true, error = null, errorMessage = null)
            when (val result = auth.signIn(identifier, password, code, state.selectedSchool?.id, state.rememberMe)) {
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
