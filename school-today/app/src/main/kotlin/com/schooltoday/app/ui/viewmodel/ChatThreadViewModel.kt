package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.ChatMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Стрічка одного діалогу й надсилання повідомлень. */
data class ChatThreadUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = true,
    val isSending: Boolean = false,
    val error: DataError? = null,
) {
    val isInitialLoading: Boolean get() = messages.isEmpty() && isLoading
}

class ChatThreadViewModel(
    container: AppContainer,
    private val chatId: Int,
) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(ChatThreadUiState())
    val state: StateFlow<ChatThreadUiState> = _state.asStateFlow()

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
                _state.value = ChatThreadUiState(
                    messages = repository.chatMessages(chatId),
                    isLoading = false,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    /** Надсилає повідомлення й оновлює стрічку; повертає false, якщо не вдалося. */
    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty() || _state.value.isSending) return

        launchData {
            _state.value = _state.value.copy(isSending = true)
            try {
                repository.sendChatMessage(chatId, message)
                _state.value = _state.value.copy(
                    messages = repository.chatMessages(chatId),
                    isSending = false,
                )
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isSending = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }
}
