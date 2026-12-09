package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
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
            val key = teacher.name.trim().lowercase(Locale.ROOT)
            if (key.isEmpty()) return@forEach
            val entry = byKey.getOrPut(key) {
                MutableTeacher(id = teacher.id, name = teacher.name.trim(), avatarUrl = teacher.avatarUrl)
            }
            if (teacher.role.isNotBlank()) entry.roles.add(teacher.role.trim())
            if (entry.avatarUrl == null && !teacher.avatarUrl.isNullOrBlank()) {
                entry.avatarUrl = teacher.avatarUrl
            }
        }
        scheduleDays.flatMap { it.lessons }.forEach { lesson ->
            val name = lesson.teacher.trim()
            if (name.isBlank()) return@forEach
            val key = name.lowercase(Locale.ROOT)
            val entry = byKey.getOrPut(key) { MutableTeacher(name = name) }
            if (lesson.subject.isNotBlank()) entry.roles.add(lesson.subject.trim())
        }
        return byKey.values
            .map {
                ClassTeacher(
                    id = it.id,
                    name = it.name,
                    role = it.roles.joinToString(", "),
                    avatarUrl = it.avatarUrl,
                )
            }
            .sortedWith { first, second -> collator.compare(first.name, second.name) }
    }

    private class MutableTeacher(
        val id: Int = 0,
        val name: String,
        var avatarUrl: String? = null,
        val roles: LinkedHashSet<String> = linkedSetOf(),
    )
}
