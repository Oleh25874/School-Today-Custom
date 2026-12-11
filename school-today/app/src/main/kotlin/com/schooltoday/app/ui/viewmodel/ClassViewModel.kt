package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.remote.decodeHtmlEntities
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.ClassTeacher
import com.schooltoday.app.model.Classmate
import com.schooltoday.app.model.DaySchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Collator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Клас обраної дитини: стіна повідомлень і однокласники в алфавітному порядку. */
data class ClassUiState(
    val className: String = "",
    val pupils: List<Classmate> = emptyList(),
    val teachers: List<ClassTeacher> = emptyList(),
    val messages: List<ClassMessage> = emptyList(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
    /** Стіна могла не завантажитись окремо — список учнів тоді все одно показуємо. */
    val messagesError: DataError? = null,
) {
    val isInitialLoading: Boolean
        get() = pupils.isEmpty() && teachers.isEmpty() && messages.isEmpty() && isLoading
}

class ClassViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(ClassUiState())
    val state: StateFlow<ClassUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val schoolClass = repository.schoolClass()
                val messagesResult = runCatching { repository.classMessages() }
                var scheduleDays = runCatching { repository.weekSchedule() }.getOrDefault(emptyList())
                if (scheduleDays.flatMap { it.lessons }.none { it.teacher.isNotBlank() }) {
                    val currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    scheduleDays = runCatching {
                        repository.weekScheduleFor(currentMonday.minusWeeks(1))
                    }.getOrDefault(emptyList())
                }
                val collator = Collator.getInstance(Locale.forLanguageTag("uk"))
                val teachers = mergeTeachers(
                    apiTeachers = schoolClass?.teachers.orEmpty(),
                    scheduleDays = scheduleDays,
                    collator = collator,
                )
                _state.value = ClassUiState(
                    className = schoolClass?.name.orEmpty(),
                    pupils = schoolClass?.pupils.orEmpty()
                        .sortedWith { first, second -> collator.compare(first.name, second.name) },
                    teachers = teachers,
                    messages = messagesResult.getOrDefault(emptyList()),
                    isLoading = false,
                    messagesError = messagesResult.exceptionOrNull()?.toDataError(),
                )
            } catch (throwable: Throwable) {
                _state.value = ClassUiState(
                    className = _state.value.className,
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    private fun mergeTeachers(
        apiTeachers: List<ClassTeacher>,
        scheduleDays: List<DaySchedule>,
        collator: Collator,
    ): List<ClassTeacher> {
        val byKey = linkedMapOf<String, MutableTeacher>()
        apiTeachers.forEach { teacher ->
            val decodedName = normalizeTeacherName(teacher.name)
            val key = decodedName.lowercase(Locale.ROOT)
            if (key.isEmpty()) return@forEach
            val entry = byKey.getOrPut(key) {
                MutableTeacher(id = teacher.id, name = decodedName, avatarUrl = teacher.avatarUrl)
            }
            addTeacherRoles(entry.roles, teacher.role)
            if (entry.avatarUrl == null && !teacher.avatarUrl.isNullOrBlank()) {
                entry.avatarUrl = teacher.avatarUrl
            }
        }
        scheduleDays.flatMap { it.lessons }.forEach { lesson ->
            val decodedName = normalizeTeacherName(lesson.teacher)
            if (decodedName.isBlank()) return@forEach
            val key = decodedName.lowercase(Locale.ROOT)
            val entry = byKey.getOrPut(key) { MutableTeacher(name = decodedName) }
            addTeacherRoles(entry.roles, lesson.subject)
        }
        return byKey.values
            .map {
                ClassTeacher(
                    id = it.id,
                    name = it.name,
                    role = it.roles.values.joinToString(", "),
                    avatarUrl = it.avatarUrl,
                )
            }
            .sortedWith { first, second -> collator.compare(first.name, second.name) }
    }

    private fun normalizeTeacherName(raw: String): String =
        raw.decodeHtmlEntities().replace(MULTI_SPACE_REGEX, " ").trim()

    private fun addTeacherRoles(target: LinkedHashMap<String, String>, rawRole: String) {
        if (rawRole.isBlank()) return
        rawRole.decodeHtmlEntities()
            .split(",")
            .forEach { part ->
                val cleaned = part
                    .replace(GROUP_SUFFIX_REGEX, "")
                    .replace(MULTI_SPACE_REGEX, " ")
                    .trim()
                if (cleaned.isEmpty()) return@forEach
                val key = cleaned.lowercase(Locale.ROOT)
                target.putIfAbsent(key, cleaned)
            }
    }

    private class MutableTeacher(
        val id: Int = 0,
        val name: String,
        var avatarUrl: String? = null,
        val roles: LinkedHashMap<String, String> = linkedMapOf(),
    )

    private companion object {
        val GROUP_SUFFIX_REGEX = Regex("\\s*\\[[^\\]]*]\\s*$")
        val MULTI_SPACE_REGEX = Regex("\\s+")
    }
}
