package com.schooltoday.app.data.auth

import android.util.Log
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.data.remote.SignInOutcome
import com.schooltoday.app.data.remote.TwoFactorMethod
import com.schooltoday.app.data.toDataError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Результат спроби входу для екрана. */
sealed interface AuthResult {
    data class SignedIn(val session: Session) : AuthResult

    /** Пароль правильний, але потрібен код: лист або застосунок-автентифікатор. */
    data class CodeRequired(val method: TwoFactorMethod) : AuthResult

    /** Невірні дані або відмова сервера; текст беремо з відповіді. */
    data class Failed(val error: DataError, val message: String? = null) : AuthResult
}

/**
 * Вхід і сесія. Після успішного `SignIn` сервер ставить identity-cookie, тому
 * подальші запити вже авторизовані — окремих токенів немає.
 */
class AuthRepository(
    private val api: SchoolApi,
    private val store: SessionStore,
    private val onSessionCleared: () -> Unit = {},
) {

    private val _session = MutableStateFlow(store.load())
    val session: StateFlow<Session?> = _session.asStateFlow()

    /** Пробує підняти збережену сесію (cookie могла ще жити). */
    suspend fun restore(): Session? {
        val stored = _session.value ?: return null
        return try {
            // Культурна cookie потрібна, щоб поля приходили українською.
            api.initialize()
            val user = api.user(stored.userId)
            if (user == null) {
                clear()
                null
            } else {
                val refreshed = stored.copy(
                    name = user.name.ifBlank { stored.name },
                    email = user.email.ifBlank { stored.email },
                    roleName = user.type.ifBlank { stored.roleName },
                )
                persist(refreshed)
            }
        } catch (error: Throwable) {
            // Немає мережі — лишаємось із тим, що збережено на диску.
            if (error.toDataError() == DataError.Unauthorized) {
                clear()
                null
            } else {
                stored
            }
        }
    }

    suspend fun signIn(
        identifier: String,
        password: String,
        code: String? = null,
        locationId: Int? = null,
    ): AuthResult = try {
        Log.d("AuthRepository", "signIn called, identifier=$identifier, locationId=$locationId")
        api.initialize()
        when (val outcome = api.signIn(identifier, password, code, locationId)) {
            is SignInOutcome.NeedsCode -> AuthResult.CodeRequired(outcome.method)

            is SignInOutcome.Rejected -> AuthResult.Failed(
                error = DataError.Unauthorized,
                message = outcome.message,
            )

            is SignInOutcome.Success -> {
                val user = api.user(outcome.userId)
                val pupils = api.pupils()
                val session = Session(
                    userId = outcome.userId,
                    name = user?.name.orEmpty(),
                    email = user?.email.orEmpty(),
                    roleName = user?.type.orEmpty(),
                    pupils = pupils.map {
                        SessionPupil(id = it.id, name = it.name, className = it.className)
                    },
                    selectedPupilId = pupils.firstOrNull()?.id,
                )
                AuthResult.SignedIn(persist(session))
            }
        }
    } catch (error: Throwable) {
        AuthResult.Failed(error.toDataError())
    }

    fun selectPupil(pupilId: Int) {
        val current = _session.value ?: return
        if (current.pupils.none { it.id == pupilId }) return
        store.selectPupil(pupilId)
        _session.value = current.copy(selectedPupilId = pupilId)
    }

    suspend fun signOut() {
        api.signOut()
        clear()
    }

    private fun persist(session: Session): Session {
        store.save(session)
        _session.value = session
        return session
    }

    private fun clear() {
        store.clear()
        _session.value = null
        onSessionCleared()
    }
}
