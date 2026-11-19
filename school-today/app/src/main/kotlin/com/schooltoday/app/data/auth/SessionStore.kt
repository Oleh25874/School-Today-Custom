package com.schooltoday.app.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import java.time.LocalDate

/**
 * Мінімум, який треба пам'ятати між запусками: хто ввійшов і за якою дитиною
 * дивитись щоденник. Сам доступ тримає cookie, а не ці поля.
 */
@Immutable
data class Session(
    val userId: String,
    val name: String,
    val email: String,
    val roleName: String,
    val pupils: List<SessionPupil>,
    val selectedPupilId: Int?,
) {
    val selectedPupil: SessionPupil? get() = pupils.firstOrNull { it.id == selectedPupilId } ?: pupils.firstOrNull()
}

@Immutable
data class SessionPupil(
    val id: Int,
    val name: String,
    val className: String,
    /** Дата народження (накопичується з API). */
    val birthday: LocalDate? = null,
)

class SessionStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("session", Context.MODE_PRIVATE)

    fun load(): Session? {
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        return Session(
            userId = userId,
            name = prefs.getString(KEY_NAME, "").orEmpty(),
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            roleName = prefs.getString(KEY_ROLE, "").orEmpty(),
            pupils = loadPupils(),
            selectedPupilId = prefs.getInt(KEY_PUPIL, -1).takeIf { it > 0 },
        )
    }

    fun save(session: Session) {
        prefs.edit {
            putString(KEY_USER_ID, session.userId)
            putString(KEY_NAME, session.name)
            putString(KEY_EMAIL, session.email)
            putString(KEY_ROLE, session.roleName)
            putInt(KEY_PUPIL, session.selectedPupilId ?: -1)
            putString(KEY_PUPILS, encodePupils(session.pupils))
        }
    }

    fun selectPupil(pupilId: Int) {
        prefs.edit { putInt(KEY_PUPIL, pupilId) }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    /** Формат простий: `id\u001Fname\u001Fclass\u001Fbirthday` через `\u001E`, щоб не тягнути JSON. */
    private fun loadPupils(): List<SessionPupil> {
        val raw = prefs.getString(KEY_PUPILS, null) ?: return emptyList()
        return raw.split(RECORD_SEPARATOR)
            .filter { it.isNotBlank() }
            .mapNotNull { record ->
                val parts = record.split(FIELD_SEPARATOR)
                val id = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                SessionPupil(
                    id = id,
                    name = parts.getOrNull(1).orEmpty(),
                    className = parts.getOrNull(2).orEmpty(),
                    birthday = parts.getOrNull(3)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                )
            }
    }

    private fun encodePupils(pupils: List<SessionPupil>): String = pupils.joinToString(RECORD_SEPARATOR) {
        "${it.id}$FIELD_SEPARATOR${it.name}$FIELD_SEPARATOR${it.className}$FIELD_SEPARATOR${it.birthday ?: ""}"
    }

    private companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_NAME = "name"
        const val KEY_EMAIL = "email"
        const val KEY_ROLE = "role"
        const val KEY_PUPIL = "pupil_id"
        const val KEY_PUPILS = "pupils"
        const val RECORD_SEPARATOR = "\u001E"
        const val FIELD_SEPARATOR = "\u001F"
    }
}
