package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.Classmate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Collator
import java.util.Locale

/** Клас обраної дитини: стіна повідомлень і однокласники в алфавітному порядку. */
data class ClassUiState(
    val className: String = "",
    val pupils: List<Classmate> = emptyList(),
    val messages: List<ClassMessage> = emptyList(),
    val isLoading: Boolean = true,
    val error: DataError? = null,
    /** Стіна могла не завантажитись окремо — список учнів тоді все одно показуємо. */
    val messagesError: DataError? = null,
) {
    val isInitialLoading: Boolean
        get() = pupils.isEmpty() && messages.isEmpty() && isLoading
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
                val collator = Collator.getInstance(Locale.forLanguageTag("uk"))
                _state.value = ClassUiState(
                    className = schoolClass?.name.orEmpty(),
                    pupils = schoolClass?.pupils.orEmpty()
                        .sortedWith { first, second -> collator.compare(first.name, second.name) },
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
}
