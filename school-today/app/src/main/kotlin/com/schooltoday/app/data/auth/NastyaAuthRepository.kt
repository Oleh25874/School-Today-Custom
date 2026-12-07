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

/** Результат спроби входу для екрана Насті. */
sealed interface NastyaAuthResult {
    data class SignedIn(val session: NastyaSession) : NastyaAuthResult

    data class CodeRequired(val method: TwoFactorMethod) : NastyaAuthResult

    data class Failed(val error: DataError, val message: String? = null) : NastyaAuthResult
}

/**
 * Вхід і сесія для акаунта Насті.
 * Використовує власні SharedPreferences (`nastya_auth_credentials.xml`) для збереження облікових даних.
 */
class NastyaAuthRepository(
    context: Context,
    val api: SchoolApi,
    private val store: NastyaSessionStore,
    /** (userId, explicitLogout): кеш видаляємо лише при явному виході. */
    private val onSessionCleared: (userId: String?, explicit: Boolean) -> Unit = { _, _ -> },
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("nastya_auth_credentials", Context.MODE_PRIVATE)

    private val _session = MutableStateFlow(store.load())
    val session: StateFlow<NastyaSession?> = _session.asStateFlow()

    data class StoredCredentials(
        val email: String,
        val password: String,
        val schoolId: Int?,
    )

    fun saveCredentials(email: String, password: String, schoolId: Int?) {
        val editor = prefs.edit()
        editor.putString(KEY_EMAIL, email)
        editor.putString(KEY_PASSWORD, password)
        editor.putInt(KEY_SCHOOL_ID, schoolId ?: -1)
        editor.apply()
    }

    fun loadCredentials(): StoredCredentials? {
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        val password = prefs.getString(KEY_PASSWORD, null) ?: return null
        val schoolId = prefs.getInt(KEY_SCHOOL_ID, -1)
        return StoredCredentials(email, password, schoolId.takeIf { it > 0 })
    }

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

    /** Пробує підняти збережену сесію (cookie може ще жити). */
    suspend fun restore(): NastyaSession? {
        val stored = _session.value ?: return null
        return try {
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
            if (error.toDataError() == DataError.Unauthorized) {
                val creds = loadCredentials()
                if (creds != null) {
                    return try {
                        val result = signIn(creds.email, creds.password, null, creds.schoolId)
                        when (result) {
                            is NastyaAuthResult.SignedIn -> result.session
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
    ): NastyaAuthResult = try {
        api.initialize()
        when (val outcome = api.signIn(identifier, password, code, locationId)) {
            is SignInOutcome.NeedsCode -> NastyaAuthResult.CodeRequired(outcome.method)

            is SignInOutcome.Rejected -> NastyaAuthResult.Failed(
                error = if (outcome.temporary) DataError.Unknown() else DataError.Unauthorized,
                message = outcome.message,
            )

            is SignInOutcome.Success -> {
                val user = api.user(outcome.userId)
                val pupils = api.pupils()
                val session = NastyaSession(
                    userId = outcome.userId,
                    name = user?.name.orEmpty(),
                    email = user?.email.orEmpty(),
                    roleName = user?.type.orEmpty(),
                    pupils = pupils.map {
                        NastyaSessionPupil(
                            id = it.id,
                            name = it.name,
                            className = it.className,
                            birthday = it.birthday,
                        )
                    },
                    selectedPupilId = pupils.firstOrNull()?.id,
                )
                if (rememberMe) {
                    saveCredentials(identifier, password, locationId)
                }
                NastyaAuthResult.SignedIn(persist(session))
            }
        }
    } catch (error: Throwable) {
        NastyaAuthResult.Failed(error.toDataError())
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

    private fun persist(session: NastyaSession): NastyaSession {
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