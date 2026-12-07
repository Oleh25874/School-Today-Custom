package com.schooltoday.app.data.auth

import android.content.Context
import android.content.SharedPreferences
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
    context: Context,
    val api: SchoolApi,
    private val store: SessionStore,
    /** (userId, explicitLogout): кеш видаляємо лише при явному виході. */
    private val onSessionCleared: (userId: String?, explicit: Boolean) -> Unit = { _, _ -> },
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("auth_credentials", Context.MODE_PRIVATE)

    private val _session = MutableStateFlow(store.load())
    val session: StateFlow<Session?> = _session.asStateFlow()

    /** Збережені облікові дані для автоматичного повторного входу (при rememberMe). */
    data class StoredCredentials(
        val email: String,
        val password: String,
        val schoolId: Int?,
    )

    /** Зберегти облікові дані для авто-входу (тільки якщо rememberMe). */
    fun saveCredentials(email: String, password: String, schoolId: Int?) {
        val editor = prefs.edit()
        editor.putString(KEY_EMAIL, email)
        editor.putString(KEY_PASSWORD, password)
        editor.putInt(KEY_SCHOOL_ID, schoolId ?: -1)
        editor.apply()
    }

    /** Завантажити збережені облікові дані (або null, якщо не зберігалися). */
    fun loadCredentials(): StoredCredentials? {
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        val password = prefs.getString(KEY_PASSWORD, null) ?: return null
        val schoolId = prefs.getInt(KEY_SCHOOL_ID, -1)
        return StoredCredentials(email, password, schoolId.takeIf { it > 0 })
    }

    /** Очистити збережені облікові дані (при явному виході). */
    fun clearCredentials() {
        val editor = prefs.edit()
        editor.remove(KEY_EMAIL)
        editor.remove(KEY_PASSWORD)
        editor.remove(KEY_SCHOOL_ID)
        editor.apply()
    }

    private companion object {
        const val KEY_EMAIL = "email"
        const val KEY_PASSWORD = "password"
        const val KEY_SCHOOL_ID = "school_id"
    }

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
                // Спробуємо автоматичний повторний вхід із збереженими обліковими даними.
                val creds = loadCredentials()
                if (creds != null) {
                    return try {
                        val result = signIn(creds.email, creds.password, null, creds.schoolId)
                        when (result) {
                            is AuthResult.SignedIn -> result.session
                            else -> { clear(); null }
                        }
                    } catch (e: Throwable) {
                        clear()
                        null
                    }
                }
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
        rememberMe: Boolean = false,
    ): AuthResult = try {
        api.initialize()
        when (val outcome = api.signIn(identifier, password, code, locationId)) {
            is SignInOutcome.NeedsCode -> AuthResult.CodeRequired(outcome.method)

            is SignInOutcome.Rejected -> AuthResult.Failed(
                error = if (outcome.temporary) DataError.Unknown() else DataError.Unauthorized,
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
                        SessionPupil(
                            id = it.id,
                            name = it.name,
                            className = it.className,
                            birthday = it.birthday,
                        )
                    },
                    selectedPupilId = pupils.firstOrNull()?.id,
                )
                // Зберігаємо облікові дані для авто-входу тільки якщо rememberMe.
                if (rememberMe) {
                    saveCredentials(identifier, password, locationId)
                }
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
        clearCredentials()
        clear(explicit = true)
    }

    private fun persist(session: Session): Session {
        store.save(session)
        _session.value = session
        return session
    }

    private fun clear(explicit: Boolean = false) {
        val userId = _session.value?.userId
        store.clear()
        _session.value = null
        onSessionCleared(userId, explicit)
    }
}
